# EKA Retrieval & Embedding Modules

## Retrieval Module

**Module:** `eka-retrieval`  
**Package:** `com.eka.retrieval`  
**Purpose:** Hybrid semantic + full-text search with optional reranking

### Architecture

```mermaid
flowchart TB
    subgraph "API (eka-web)"
        SC[SearchController<br/>GET /api/v1/search]
    end

    subgraph "eka-retrieval"
        RS[RetrievalService]
        MFB[MetadataFilterBuilder]
        
        subgraph "Persistence"
            VSR[VectorSearchRepository<br/>ANN Cosine]
            FSR[FtsSearchRepository<br/>ts_rank]
        end
        
        subgraph "Reranking"
            CRA[CohereRerankingAdapter]
        end
    end

    subgraph "eka-graph"
        GA[GraphAdapter<br/>Neo4j traversal]
    end

    subgraph "eka-embedding"
        ES[EmbeddingService]
    end

    subgraph "Infrastructure"
        PG[(PostgreSQL + pgvector)]
        Redis[(Redis)]
        Neo4j[(Neo4j)]
    end

    subgraph "External"
        Cohere[Cohere API<br/>rerank-english-v3.0]
    end

    subgraph "eka-common"
        EP[EmbeddingPort]
        RP[RerankingPort]
    end

    SC --> RS
    RS --> ES
    RS --> VSR
    RS --> FSR
    RS --> CRA
    RS --> MFB
    
    ES --> EP
    CRA --> RP
    
    VSR --> PG
    FSR --> PG
    CRA --> Cohere
    
    RP --> Cohere

    SC --> SCache[SearchCacheService<br/>Redis]
    SCache --> Redis
```

---

### Search Flow

```mermaid
sequenceDiagram
    participant User
    participant SC as SearchController
    participant Cache as SearchCacheService
    participant RS as RetrievalService
    participant ES as EmbeddingService
    participant PG as PostgreSQL
    participant Cohere

    User->>SC: GET /api/v1/search?q=...&mode=hybrid&repo=...
    SC->>Cache: get(query, mode, size)
    alt Cache hit
        Cache-->>SC: Cached SearchResult
        SC-->>User: Cached result (MDC: cacheHit=true)
    else Cache miss
        Cache-->>SC: Empty
        SC->>RS: retrieveHybrid(query, topK=8, filters)
        
        par Semantic Search (ANN)
            RS->>ES: embed(query)
            ES-->>RS: float[1536] vector
            RS->>PG: findTopKFiltered(vector, topK, repo, lang)
            PG-->>RS: Top-K results with cosine distance
            
        and Full-Text Search (FTS)
            RS->>PG: findTopKIdsByFtsFiltered(query, topK, repo, lang)
            PG-->>RS: Top-K results with ts_rank
        end
        
        RS->>RS: Merge via RRF<br/>1.0 / (60 + rank_vector) +<br/>1.0 / (60 + rank_fts)
        
        opt Graph augmentation
            RS->>GA: findRelatedEntities(filePath)
            GA->>Neo4j: MATCH (n)-[:RELATES_TO]->(related)
            Neo4j-->>GA: Related node labels
            GA-->>RS: List<String> entities
            RS->>RS: Augment ChunkResult.metadata
        end
        
        opt Reranking enabled
            RS->>Cohere: rerank(query, topK*2 candidates)
            Cohere-->>RS: Re-ranked results
        end
        
        RS-->>SC: SearchResult (topK)
        
        SC->>Cache: set(query, mode, size, result)
        SC-->>User: SearchResult with results, totalHits, page
    end
```

---

### RetrievalService

| Method                                 | Description                            |
|----------------------------------------|----------------------------------------|
| `retrieve(query, topK)`                | Pure semantic (vector) search          |
| `retrieveHybrid(query, topK)`          | Concurrent vector + FTS with RRF merge |
| `retrieveHybrid(query, topK, filters)` | Same with metadata filtering           |

**Scoring (Reciprocal Rank Fusion):**

```
score = (1.0 / (60 + vector_rank)) + (1.0 / (60 + fts_rank))
```

Results from both legs are merged by chunk ID with additive scoring, sorted descending. Top `topK * 2` candidates are
sent to reranker, final `topK` returned.

### MetadataFilterBuilder

Builder pattern for constructing dynamic WHERE clauses:

| Filter         | SQL Generated           | Example             |
|----------------|-------------------------|---------------------|
| `repository()` | `AND repository = ?`    | Filter by repo name |
| `language()`   | `AND language = ?`      | Filter by language  |
| `branch()`     | `AND branch = ?`        | Filter by branch    |
| `section()`    | `AND section = ?`       | Filter by section   |
| `fileType()`   | `AND file_path ILIKE ?` | `%.java` filter     |
| `tags()`       | `AND tags @> ?::text[]` | Array containment   |

### VectorSearchRepository

Native SQL queries against the `document_chunks` table:

- **`findTopK(embedding, topK)`:** `ORDER BY embedding <=> :embedding LIMIT :topK`
- **`findTopKFiltered(embedding, topK, repository, language)`:** Same with nullable repo + language filters

Uses the IVFFlat index with 100 lists and `vector_cosine_ops`.

### FtsSearchRepository

Full-text search via PostgreSQL GIN index:

- **`findTopKIdsByFts(query, topK)`:**
  `WHERE to_tsvector('english', content) @@ plainto_tsquery('english', :query) ORDER BY ts_rank(...) DESC`
- **`findTopKIdsByFtsFiltered(...)`:** Same with nullable filters

### CohereRerankingAdapter

Implements `RerankingPort`:

- Endpoint: `POST https://api.cohere.com/v2/rerank`
- Model: `rerank-english-v3.0`
- Graceful degradation: returns original candidates on failure

---

## Graph-Augmented Retrieval

When Graph RAG is enabled, search results are augmented with related entities from the knowledge graph.

### Flow

1. After RRF merge, for each top-K result, `RetrievalService` calls `GraphContextPort.findRelatedEntities(filePath, 3)`
2. Neo4j traverses `(:KnowledgeNode {filePath: "..."})-[:RELATES_TO]->(related)`
3. Related entity labels are added to `ChunkResult.metadata["relatedEntities"]`
4. `ContextBuilder` renders them in the prompt: `Related: CLASS: PaymentService`

### Benefits

- **Cross-file discovery**: answers mention related entities even when only one file appears in the chunk results
- **Relationship-aware answers**: LLM sees inheritance (`EXTENDS`), implementation (`IMPLEMENTS`), and method call (`CALLS`) edges
- **No additional embedding cost**: graph traversal is sub-millisecond for typical results

### Configuration

```yaml
eka:
  graph:
    enabled: true   # disabled by default; requires Neo4j running

spring:
  neo4j:
    uri: bolt://localhost:7687
```

---

## Embedding Module

**Module:** `eka-embedding`  
**Package:** `com.eka.embedding`  
**Purpose:** Generates 1536-dimensional vector embeddings with Redis caching

### Architecture

```mermaid
flowchart TB
    subgraph "Clients of EmbeddingPort"
        Ingestion[eka-ingestion<br/>Chunk Embedding]
        Retrieval[eka-retrieval<br/>Query Embedding]
    end

    subgraph "eka-embedding"
        ES[EmbeddingService]
        ECA[EmbeddingCacheAdapter]
        OEA[OpenAiEmbeddingAdapter]
        VEA[VoyageEmbeddingAdapter]
    end

    subgraph "Cache"
        Redis[(Redis<br/>7-day TTL)]
    end

    subgraph "External"
        OpenAI[OpenAI<br/>text-embedding-3-large]
        Voyage[Voyage AI<br/>voyage-3-large]
    end

    Ingestion --> ES
    Retrieval --> ES
    
    ES --> ECA
    ECA --> Redis
    ES --> |openai default| OEA
    OEA --> OpenAI
    ES -.-> |voyage config| VEA
    VEA -.-> Voyage
```

### EmbeddingService

- Implements `EmbeddingPort` (conditional on missing bean)
- SHA-256 hash → cache key → check Redis → API call → cache result
- Provider selection via `eka.embedding.provider` config (default: `"openai"`)

### OpenAiEmbeddingAdapter

Wraps Spring AI's `EmbeddingModel` using `text-embedding-3-large`.

### VoyageEmbeddingAdapter

Direct HTTP call to `https://api.voyageai.com/v1/embeddings` with `voyage-3-large` model.

### EmbeddingCacheAdapter

Redis-based cache:

- Key prefix: `embedding:<sha256>`
- TTL: 7 days
- Serialization: Jackson JSON array of floats
