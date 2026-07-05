# Graph RAG Module

Knowledge graph integration for EKA's RAG pipeline — extracted entities and relationships from ingested code chunks, stored in Neo4j, traversed during retrieval to enrich search results with related entities.

## Overview

```
User Query → RetrievalService → GraphContextPort.findRelatedEntities(filePath)
                                     ↓
                               Neo4j Cypher: MATCH (n)-[:RELATES_TO]->(related)
                                     ↓
                               Related entities → ChunkResult.metadata.relatedEntities
                                     ↓
                               ContextBuilder renders "Related: ClassA, methodB" → LLM
```

## Architecture

```
eka-graph/
├── domain/
│   ├── model/
│   │   └── GraphNode.java        — Neo4j @Node("KnowledgeNode") entity
│   └── port/
│       └── GraphRepository.java  — Spring Data Neo4j repository
├── application/
│   └── service/
│       └── EntityExtractor.java  — Regex + LLM entity extraction
└── infrastructure/
    └── GraphAdapter.java          — Implements GraphContextPort

eka-common/
└── domain/port/
    └── GraphContextPort.java      — Port interface (findRelated, storeEntities)
```

## Entity Model (Neo4j Schema)

```cypher
// Node
(:KnowledgeNode {
  id: "node_{uuid}",
  label: "InvoiceService",       // Entity name
  type: "CLASS",                 // CLASS | FUNCTION | API | IMPORT | CONCEPT
  sourceChunkId: "uuid",
  filePath: "src/main/java/...",
  repository: "billing-service"
})

// Relationship
(:KnowledgeNode)-[:RELATES_TO]->(:KnowledgeNode)
```

### Entity Types

| Type | Extracted From | Example |
|------|---------------|---------|
| `CLASS` | Java/Kotlin class, interface, enum, record | `InvoiceService` |
| `FUNCTION` | Method declaration, function def | `createInvoice` |
| `API` | HTTP method + path pattern | `POST /api/invoices` |
| `IMPORT` | Import/require statements | `com.example.dto` |

## Extraction

### Regex Mode (default)

The `EntityExtractor` uses pattern matching to find:

- **Classes**: `class|interface|enum|record|trait|object Name`
- **Methods**: `public|private String name(`
- **Functions**: `def|fun|fn|func name` (Python/Kotlin/Go/Rust)
- **API endpoints**: `GET|POST /path`
- **Imports**: `import|require package`

### Relationship Inference

After extraction, relationships are inferred from the same chunk content:

| Relationship | Trigger | Example |
|-------------|---------|---------|
| `EXTENDS` | `class Foo extends Bar` | `InvoiceService → BaseService` |
| `IMPLEMENTS` | `class Foo implements Bar` | `InvoiceService → PaymentGateway` |
| `CALLS` | `foo.bar()` | `InvoiceService → PaymentService` |

## Ingestion Integration

After chunks are upserted to pgvector, `IngestionConsumer` calls `graphContextPort.storeEntities()`:

```java
for (var chunk : enriched) {
    graphContextPort.storeEntities(
        chunk.getId().toString(),
        chunk.getContent(),
        chunk.getFilePath(),
        chunk.getRepository());
}
```

The adapter:
1. Extracts entities via `EntityExtractor.extract()`
2. Saves new nodes to Neo4j (dedup by label+filePath)
3. Infers relationships via `EntityExtractor.inferRelationships()`
4. Persists `RELATES_TO` edges

## Retrieval Integration

`RetrievalService.mergeAndRerank()` augments each `ChunkResult` with related entities:

```java
List<String> related = graph.findRelatedEntities(
    r.metadata().getOrDefault("filePath", ""), 3);
if (!related.isEmpty()) {
    meta.put("relatedEntities", String.join(", ", related));
}
```

The chat `ContextBuilder` renders these as additional context:

```
[1] src/main/java/InvoiceService.java
  Related: CLASS: PaymentService, CLASS: BaseService
  public class InvoiceService extends BaseService { ...
```

## Configuration

```yaml
eka:
  graph:
    enabled: false              # Enable to activate Neo4j integration

spring:
  neo4j:
    uri: bolt://localhost:7687  # Neo4j connection
    authentication:
      username: neo4j
      password: password
```

When `eka.graph.enabled: false` (default), the app uses a no-op fallback `GraphContextPort` bean — all graph operations are no-ops with zero overhead.

## Neo4j Setup (Docker)

```yaml
# Add to docker-compose.yml
neo4j:
  image: neo4j:5-community
  environment:
    NEO4J_AUTH: neo4j/password
  ports:
    - "7474:7474"   # Browser UI
    - "7687:7687"   # Bolt protocol
  volumes:
    - neo4jdata:/data
```

## Limitations & Upgrade Path

| Limitation | Upgrade |
|-----------|---------|
| Regex extraction only | Tree-sitter for multi-language AST parsing |
| No cross-chunk entity dedup | Dedup by label+repository across all chunks |
| No graph in reranking signal | Use graph traversal score as RRF signal |
| No explicit entity-to-chunk join | Store chunk embedding in Neo4j for hybrid graph+vector search |