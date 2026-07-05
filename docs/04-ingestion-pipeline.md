# EKA Ingestion Pipeline

**Module:** `eka-ingestion`  
**Package:** `com.eka.ingestion`  
**Pattern:** Event-driven, Kafka-based async pipeline

---

## Architecture

```mermaid
flowchart LR
    subgraph "API Layer (eka-web)"
        SourceCtrl[SourceController]
        FailedCtrl[FailedJobController]
    end

    subgraph "Kafka"
        ReqTopic[ingestion-requests<br/>6 partitions]
        StatusTopic[ingestion-status<br/>1 partition]
        DLQ[ingestion-dlq<br/>1 partition]
    end

    subgraph "Ingestion Service"
        IngPub[IngestionPublisher]
        IngCon[Ingestion Consumer<br/>concurrency=3]
        ConnFactory[Connector Factory]
        Chunking[Chunking Service]
        Enricher[Metadata Enricher]
        VecWriter[Vector Store Writer]
        StatusPub[Status Publisher]
    end

    subgraph "Connectors"
        GitHub[GitHub Connector]
        GitLab[GitLab Connector]
        Confluence[Confluence Connector]
        Jira[Jira Connector]
        PDF[PDF Connector]
        Swagger[Swagger Connector]
        MD[Markdown Connector]
        Web[Web Connector]
    end

    subgraph "DLQ Handler"
        DLQCon[DLQ Consumer]
        FailedRepo[(Failed Jobs)]
    end

    subgraph "Storage"
        PG[(PostgreSQL)]
    end

    subgraph "Embedding"
        EmbedSvc[Embedding Service]
    end

    subgraph "Knowledge Graph"
        GraphAdapter[Graph Adapter]
        EntityExt[Entity Extractor]
        Neo4j[(Neo4j)]
    end

    SourceCtrl --> |"POST /:id/sync"| IngPub
    IngPub --> |"IngestionRequestEvent"| ReqTopic
    ReqTopic --> IngCon
    IngCon --> ConnFactory
    ConnFactory --> GitHub
    ConnFactory --> GitLab
    ConnFactory --> Confluence
    ConnFactory --> Jira
    ConnFactory --> PDF
    ConnFactory --> Swagger
    ConnFactory --> MD
    ConnFactory --> Web
    
    IngCon --> Chunking
    Chunking --> Enricher
    Enricher --> EmbedSvc
    EmbedSvc --> VecWriter
    VecWriter --> PG
    
    IngCon --> GraphAdapter
    GraphAdapter --> EntityExt
    GraphAdapter --> Neo4j
    IngCon --> StatusPub
    StatusPub --> StatusTopic
    
    IngCon -.-x DLQ
    DLQ --> DLQCon
    DLQCon --> FailedRepo
    FailedRepo --> FailedCtrl
    FailedCtrl --> |"POST /:id/retry"| IngPub
```

---

## Flow: End-to-End Ingestion

```mermaid
sequenceDiagram
    participant Admin as Admin User
    participant API as SourceController
    participant Pub as IngestionPublisher
    participant Kafka
    participant Consumer as IngestionConsumer
    participant Factory as ConnectorFactory
    participant Conn as Connector
    participant Chunk as ChunkingService
    participant Embed as EmbeddingService
    participant DB as PostgreSQL

    Admin->>API: POST /api/v1/admin/sources/{id}/sync
    API->>Pub: publish(sourceId)
    Pub->>Kafka: IngestionRequestEvent
    Note over Kafka: Partition by sourceId
    
    Consumer->>Kafka: Poll & consume event
    Consumer->>DB: Load Source from DB
    Consumer->>Factory: get(sourceType)
    Factory->>Consumer: Connector impl
    
    Consumer->>Conn: fetch(source)
    Conn->>Conn: Recursively traverse / query
    Conn-->>Consumer: List<Document>
    
    loop For each document
        Consumer->>DB: Publish PROCESSING status
        Consumer->>Chunk: chunk(document)
        
        alt Code file
            Chunk->>Chunk: CodeAwareSplitter (function boundaries)
        else Markdown / HTML
            Chunk->>Chunk: HeadingAwareSplitter (heading boundaries)
        else Other
            Chunk->>Chunk: Character-based sliding window
        end
        Chunk-->>Consumer: List<DocumentChunk>
        
        Consumer->>Consumer: enrich chunks with metadata
        
        loop For each chunk
            Consumer->>Embed: embed(chunk.content)
            Embed-->>Consumer: float[1536] embedding
        end
        
        Consumer->>DB: INSERT INTO document_chunks (ON CONFLICT id DO UPDATE)
        Consumer->>DB: Mark document DONE
        Consumer->>Kafka: Publish DONE status
    end
    
    Consumer-->>Kafka: Ack
    API-->>Admin: 200 OK
```

---

## Connector Details

| Connector               | Source Type  | Dependencies            | Strategy                                                                                                                                                                           |
|-------------------------|--------------|-------------------------|------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **GitHubConnector**     | `GITHUB`     | Kohsuke GitHub API      | Recursive directory traversal; allowed extensions: .java, .ts, .tsx, .js, .py, .md, .yaml, .json, .xml; exludes node_modules/.git/dist/build/target/__pycache__; 1MB max file size |
| **GitLabConnector**     | `GITLAB`     | REST API via HttpClient | Same pattern as GitHub, paginated project tree                                                                                                                                     |
| **ConfluenceConnector** | `CONFLUENCE` | Confluence REST API     | Fetches all pages via /wiki/rest/api/content; paginates 100/page; strips HTML via Jsoup                                                                                            |
| **JiraConnector**       | `JIRA`       | Jira REST API           | Searches via JQL; extracts key, summary, description, status; max 100 issues                                                                                                       |
| **SwaggerConnector**    | `SWAGGER`    | Swagger Parser          | Parses OpenAPI v3; generates one doc per endpoint + global doc                                                                                                                     |
| **PdfConnector**        | `PDF`        | Apache Tika             | Extracts text from local PDF files                                                                                                                                                 |
| **MarkdownConnector**   | `MARKDOWN`   | URL/local file          | Reads remote URL or local file; title from first `#` heading                                                                                                                       |
| **WebConnector**        | `WEB`        | Jsoup                   | BFS crawler: max depth 2, max 50 pages, 1s rate limit, User-Agent: EKA-Bot/1.0                                                                                                     |

---

## Chunking Strategies

```mermaid
flowchart TD
    Doc[Document] --> Route{File Type?}
    
    Route --> |"Java, Kotlin, TypeScript,<br/>JavaScript, Python,<br/>Go, Scala, Rust"| Code[CodeAwareSplitter]
    Route --> |"md, markdown, txt,<br/>html, htm, confluence"| Heading[HeadingAwareSplitter]
    Route --> |"Other"| Char[Character-based<br/>Sliding Window]
    
    Code --> |"Function boundaries"| Func[Split at function/method<br/>using language-specific regex]
    Func --> |"Section > 2000 chars"| CodeFallback[Recursive split<br/>with 256 overlap]
    
    Heading --> |"ATX headings # - ####"| Sections[Split at heading boundaries]
    Sections --> |"Section > 1600 chars"| HeadFallback[Sliding window<br/>with 200 overlap]
    
    Char --> |"2048 char chunks"| Win[Sliding window<br/>with 256 overlap]
```

| Splitter                 | Max Chunk  | Overlap   | Strategy                                                                |
|--------------------------|------------|-----------|-------------------------------------------------------------------------|
| **CodeAwareSplitter**    | 2000 chars | 256 chars | Regex-based function/method boundary detection; fallback to character   |
| **HeadingAwareSplitter** | 1600 chars | 200 chars | Splits on `#` - `####` ATX headings; heading prepended as section label |
| **Character fallback**   | 2048 chars | 256 chars | Recursive sliding window                                                |

---

## Graph RAG Entity Storage

After chunk embedding and pgvector upsert, the ingestion consumer calls `GraphContextPort.storeEntities()` to extract and persist entities in Neo4j.

### Flow

```
VectorStoreWriter.upsert(enriched)
         │
         ▼
for each chunk:
  GraphContextPort.storeEntities(chunkId, content, filePath, repository)
         │
         ├── EntityExtractor.extract() → List<GraphNode>
         ├── graphRepository.save()    → Neo4j KnowledgeNode
         ├── EntityExtractor.inferRelationships() → List<Relation>
         └── graphRepository.save(source→target RELATES_TO)
```

Enabled when `eka.graph.enabled: true` (default: false). Disabled instances use a no-op fallback.

---

## Kafka Topics

| Topic                | Partitions | Retention | Purpose                     |
|----------------------|------------|-----------|-----------------------------|
| `ingestion-requests` | 6          | 7 days    | Ingestion work items        |
| `ingestion-status`   | 1          | default   | Status updates (SSE bridge) |
| `ingestion-dlq`      | 1          | default   | Dead letter queue           |

## Error Handling

- **3 retries** at 2-second intervals before DLQ routing
- **DLQ consumer** persists failed jobs to `failed_jobs` table
- **FailedJobController** allows manual retry (re-publishes event, deletes failure record)
