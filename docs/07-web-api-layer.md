# EKA Web Layer — REST API

**Module:** `eka-web`  
**Package:** `com.eka.web`  
**Purpose:** RESTful HTTP API with SSE streaming

---

## API Map

```mermaid
flowchart LR
    subgraph "eka-web"
        subgraph "Chat"
            CC[ChatController<br/>POST /api/v1/chat]
            ConvC[ConversationController<br/>GET/DELETE /api/v1/conversations]
        end
        
        subgraph "Search"
            SC[SearchController<br/>GET /api/v1/search]
        end
        
        subgraph "AI Features"
            ArchC[Architecture]
            SeqC[Sequence Diagram]
            LogC[Log Analysis]
            TestC[Generate Tests]
            ClientC[Generate Client]
            PRC[Review PR]
            CompareC[Compare APIs]
            ExplainC[Explain API]
            PostmanC[Generate Postman]
            SumC[Summarize Repo]
        end
        
        subgraph "Admin"
            SourceCtrl[SourceController<br/>/api/v1/admin/sources]
            FailedCtrl[FailedJobController<br/>/api/v1/admin/failed-jobs]
            UserCtrl[UserController<br/>/api/v1/admin/users]
            PTCtrl[PromptTemplateController<br/>/api/v1/admin/prompt-templates]
        end
        
        subgraph "Feedback"
            FBCtrl[FeedbackController POST /api/v1/messages/:id/feedback]
        end
        
        subgraph "Common"
            GEH[GlobalExceptionHandler]
            ER[ErrorResponse]
        end
    end

    subgraph "eka-chat"
        CS[ChatService]
        AFS[AiFeatureService]
        PTS[PromptTemplateService]
    end
    
    subgraph "eka-retrieval"
        RS[RetrievalService]
    end
    
    subgraph "eka-ingestion"
        IP[IngestionPublisher]
    end

    subgraph "eka-auth"
        SC[SecurityConfig]
    end

    CC --> CS
    ConvC --> CS
    SC --> RS
    SourceCtrl --> IP
    PTCtrl --> PTS
    ArchC --> AFS
    SeqC --> AFS
    LogC --> AFS
    TestC --> AFS
    ClientC --> AFS
    PRC --> AFS
    CompareC --> AFS
    ExplainC --> AFS
    PostmanC --> AFS
    SumC --> AFS
```

---

## API Endpoints Reference

### Chat

| Method   | Path                         | Auth              | Description                          |
|----------|------------------------------|-------------------|--------------------------------------|
| `POST`   | `/api/v1/chat`               | ADMIN / DEVELOPER | Send message + stream response (SSE) |
| `GET`    | `/api/v1/conversations`      | ADMIN / DEVELOPER | List user's conversations            |
| `GET`    | `/api/v1/conversations/{id}` | ADMIN / DEVELOPER | Get conversation messages            |
| `DELETE` | `/api/v1/conversations/{id}` | ADMIN / DEVELOPER | Delete conversation                  |

**POST /api/v1/chat**

```
Request:
{
  "message": "How does the auth module work?",
  "conversationId": "uuid-here"  // omit for new conversation
}

Response: text/event-stream (Flux<String>)
```

### Search

| Method | Path             | Auth          | Description            |
|--------|------------------|---------------|------------------------|
| `GET`  | `/api/v1/search` | authenticated | Hybrid/semantic search |

**GET /api/v1/search**

```
Query parameters:
  q         - Search query (required)
  mode      - "semantic" or "hybrid" (default: hybrid)
  page      - Page number (default: 0)
  size      - Results per page (default: 10)
  repo      - Filter by repository
  language  - Filter by language
  branch    - Filter by branch
  section   - Filter by section
  fileType  - Filter by file extension (e.g., "java")
  tags      - Filter by tags (comma-separated)

Response: SearchResult { results: ChunkResult[], totalHits: long, page: int }
```

### AI Features (all POST /api/v1/ai/*, ADMIN / DEVELOPER)

| Endpoint            | Request `AiRequest`                             | Response                         |
|---------------------|-------------------------------------------------|----------------------------------|
| `/architecture`     | `{ prompt, context? }`                          | `{ result }`                     |
| `/sequence-diagram` | `{ prompt, context? }`                          | `{ result }` — Mermaid.js        |
| `/log-analysis`     | `{ prompt, context: { logs } }`                 | `{ result }`                     |
| `/generate-tests`   | `{ prompt, context: { endpoint, language } }`   | `{ result }`                     |
| `/generate-client`  | `{ prompt, context: { baseUrl, language } }`    | `{ result }`                     |
| `/review-pr`        | `{ prompt, context: { diff, repository } }`     | `{ result }`                     |
| `/compare-apis`     | `{ prompt, context: { specB } }`                | `{ result }`                     |
| `/explain-api`      | `{ prompt, context: { endpoint } }`             | `{ result }`                     |
| `/generate-postman` | `{ prompt, context: { endpoint, baseUrl } }`    | `{ result }` — Postman v2.1 JSON |
| `/summarize-repo`   | `{ prompt, context: { repository, language } }` | `{ result }`                     |

### Admin

| Method   | Path                                       | Auth  | Description           |
|----------|--------------------------------------------|-------|-----------------------|
| `POST`   | `/api/v1/admin/sources`                    | ADMIN | Create new source     |
| `GET`    | `/api/v1/admin/sources`                    | ADMIN | List all sources      |
| `POST`   | `/api/v1/admin/sources/{id}/sync`          | ADMIN | Trigger ingestion     |
| `DELETE` | `/api/v1/admin/sources/{id}`               | ADMIN | Delete source         |
| `GET`    | `/api/v1/admin/sources/{id}/status/stream` | ADMIN | SSE ingestion status  |
| `GET`    | `/api/v1/admin/failed-jobs`                | ADMIN | List failed jobs      |
| `POST`   | `/api/v1/admin/failed-jobs/{id}/retry`     | ADMIN | Retry failed job      |
| `GET`    | `/api/v1/admin/users`                      | ADMIN | List all users        |
| `PATCH`  | `/api/v1/admin/users/{id}/role`            | ADMIN | Update user role      |
| `GET`    | `/api/v1/admin/prompt-templates`           | ADMIN | List prompt templates |
| `POST`   | `/api/v1/admin/prompt-templates`           | ADMIN | Create template       |
| `PUT`    | `/api/v1/admin/prompt-templates/{id}`      | ADMIN | Update template       |
| `DELETE` | `/api/v1/admin/prompt-templates/{id}`      | ADMIN | Deactivate template   |

### Feedback

| Method | Path                             | Auth              | Description     |
|--------|----------------------------------|-------------------|-----------------|
| `POST` | `/api/v1/messages/{id}/feedback` | ADMIN / DEVELOPER | Submit feedback |

**POST /api/v1/messages/{id}/feedback**

```
Request:
{
  "rating": 4,          // 0-5
  "comment": "Helpful", // optional
  "query": "..."        // optional, for reranker signal
}
```

---

## SSE Streaming

```mermaid
sequenceDiagram
    participant Client
    participant SourceCtrl as SourceController
    participant Sink as Sinks.Many<IngestionStatusDto>
    participant Consumer as IngestionStatusConsumer (Kafka)
    participant Kafka

    Client->>SourceCtrl: GET /sources/{id}/status/stream
    SourceCtrl->>Sink: Subscribe & filter by sourceId
    
    par Ingestion Pipeline
        Kafka-->>Consumer: IngestionStatusEvent
        Consumer->>Sink: emit(IngestionStatusDto)
    end
    
    Sink-->>SourceCtrl: Flux<IngestionStatusDto>
    SourceCtrl-->>Client: text/event-stream
    
    Note over Client,SourceCtrl: Connection stays open
    Note over SourceCtrl,Sink: Connection closed when<br/>ingestion completes
```

---

## Error Response Format

All errors return consistent structure:

```json
{
  "status": 400,
  "error": "Bad Request",
  "message": "message: must not be blank",
  "path": "/api/v1/chat",
  "timestamp": "2026-07-02T10:30:00Z"
}
```

| HTTP Status | Condition                                    |
|-------------|----------------------------------------------|
| 400         | Validation errors / IllegalArgumentException |
| 401         | Unauthenticated                              |
| 403         | Forbidden (wrong role)                       |
| 429         | Rate limited                                 |
| 500         | Internal server error                        |
