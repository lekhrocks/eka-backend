# EKA Common Module — Shared Domain

**Module:** `eka-common`  
**Package:** `com.eka.common`  
**Purpose:** Shared domain models, DTOs, enums, and port interfaces used by all modules

---

## Module Structure

```mermaid
flowchart TB
    subgraph "eka-common"
        direction TB
        
        subgraph "DTOs (application.dto)"
            AiRequest
            AiResponse
            ChatRequest
            ChatResponse
            ChunkResult
            Citation
            IngestionRequestEvent
            IngestionStatusDto
            IngestionStatusEvent
            SearchRequest
            SearchResult
        end
        
        subgraph "Domain Models"
            User
            Source
            Document
            DocumentChunk
            Conversation
            Message
            Feedback
            PromptTemplate
            FailedJob
            SourceTeam
        end
        
        subgraph "Enums"
            Role[ADMIN, DEVELOPER, READ_ONLY]
            SourceType[GITHUB, GITLAB, CONFLUENCE, JIRA, PDF, MARKDOWN, SWAGGER, WEB]
            Intent[CODE_QUERY, API_QUERY, ARCHITECTURE_QUERY, LOG_ANALYSIS, DOCUMENT_QA, GENERAL]
            IngestionStatus[PENDING, PROCESSING, DONE, FAILED]
        end
        
        subgraph "Ports"
            EmbeddingPort
            LlmPort
            RerankingPort
        end
        
        subgraph "Config"
            JacksonConfig
            VectorSerializer
        end
    end

    subgraph "Consumer Modules"
        Auth[eka-auth]
        Chat[eka-chat]
        Ingest[eka-ingestion]
        Retrieve[eka-retrieval]
        Embed[eka-embedding]
        Web[eka-web]
    end

    Auth --> User
    Auth --> Role
    Chat --> Conversation
    Chat --> Message
    Chat --> PromptTemplate
    Chat --> Intent
    Chat --> AiRequest
    Chat --> AiResponse
    Chat --> ChatRequest
    Chat --> ChatResponse
    Chat --> Citation
    Chat --> LlmPort
    Ingest --> Source
    Ingest --> Document
    Ingest --> DocumentChunk
    Ingest --> FailedJob
    Ingest --> SourceTeam
    Ingest --> SourceType
    Ingest --> IngestionStatus
    Ingest --> IngestionRequestEvent
    Ingest --> IngestionStatusEvent
    Ingest --> EmbeddingPort
    Retrieve --> DocumentChunk
    Retrieve --> ChunkResult
    Retrieve --> SearchRequest
    Retrieve --> SearchResult
    Retrieve --> EmbeddingPort
    Retrieve --> RerankingPort
    Embed --> EmbeddingPort
```

---

## DTOs

All DTOs are Java `record` types in `com.eka.common.application.dto`.

| DTO                       | Fields                                                                                                               | Purpose                          |
|---------------------------|----------------------------------------------------------------------------------------------------------------------|----------------------------------|
| **AiRequest**             | `@NotBlank String prompt`, `Map<String, String> context`                                                             | AI feature request               |
| **AiResponse**            | `String result`                                                                                                      | AI feature response              |
| **ChatRequest**           | `@NotBlank String message`, `UUID conversationId`                                                                    | Chat request (new or continuing) |
| **ChatResponse**          | `String answer`, `List<Citation> citations`, `UUID conversationId`                                                   | Chat response with sources       |
| **ChunkResult**           | `UUID chunkId`, `String content`, `double score`, `Map<String,String> metadata`                                      | Single search hit                |
| **Citation**              | `UUID chunkId`, `String title`, `String filePath`, `String repository`, `String snippet`, `String url`               | Source citation                  |
| **IngestionRequestEvent** | `UUID sourceId`, `String sourceType`, `String triggeredBy`, `Instant requestedAt`                                    | Ingestion work item              |
| **IngestionStatusDto**    | `UUID sourceId`, `UUID documentId`, `String status`, `int totalChunks`, `int processedChunks`, `String errorMessage` | Ingestion progress snapshot      |
| **IngestionStatusEvent**  | (same as Dto + `Instant timestamp`, defaults to `Instant.now()`)                                                     | Ingestion progress event         |
| **SearchRequest**         | `String query`, `Map<String,String> filters`, `int page` (0), `int size` (10)                                        | Search request with pagination   |
| **SearchResult**          | `List<ChunkResult> results`, `long totalHits`, `int page`                                                            | Paginated search results         |

## Enums

| Enum                | Values                                                                                    | Used By                         |
|---------------------|-------------------------------------------------------------------------------------------|---------------------------------|
| **Role**            | `ADMIN`, `DEVELOPER`, `READ_ONLY`                                                         | User authorization              |
| **SourceType**      | `GITHUB`, `GITLAB`, `CONFLUENCE`, `JIRA`, `PDF`, `MARKDOWN`, `SWAGGER`, `WEB`             | Knowledge source classification |
| **Intent**          | `CODE_QUERY`, `API_QUERY`, `ARCHITECTURE_QUERY`, `LOG_ANALYSIS`, `DOCUMENT_QA`, `GENERAL` | Query intent classification     |
| **IngestionStatus** | `PENDING`, `PROCESSING`, `DONE`, `FAILED`                                                 | Document ingestion lifecycle    |

## Domain Models

All models are JPA `@Entity` with Lombok (`@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor`), UUID
primary keys (`GenerationType.UUID`), and auto-set `createdAt`/`updatedAt` timestamps.

See [Database Schema](./03-database-schema.md) for full ERD and column details.

## Port Interfaces (Hexagonal Architecture)

```
┌────────────────────────────────────────────────┐
│                   Application                  │
│   (eka-ingestion, eka-chat, eka-retrieval)     │
│         ┌──────────────────────┐               │
│         │   Domain Services    │               │
│         │   (use ports)        │               │
│         └────────┬─────────────┘               │
│                  │ uses                        │
│         ┌───────▼──────────┐                   │
│         │   Port Interface │                   │
│         │   (outbound)     │                   │
│         └───────┬──────────┘                   │
└─────────────────┼──────────────────────────────┘
                  │ implements
          ┌───────▼──────────┐
          │   Adapter        │
          │  (infrastructure)│
          └──────────────────┘
```

| Port              | Method(s)                                           | Implementations                                                                   |
|-------------------|-----------------------------------------------------|-----------------------------------------------------------------------------------|
| **EmbeddingPort** | `float[] embed(String text)`                        | `OpenAiEmbeddingAdapter`, `VoyageEmbeddingAdapter`, `MockEmbeddingAdapter` (test) |
| **LlmPort**       | `Flux<String> stream(system, user)`                 | `LlmAdapter` (Spring AI → Anthropic / OpenAI / Ollama), `MockLlmAdapter` (test)   |
| **RerankingPort** | `List<ChunkResult> rerank(query, candidates, topK)` | `CohereRerankingAdapter`                                                          |
