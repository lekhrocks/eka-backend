# EKA Database Schema

**Migration tool:** Flyway  
**Location:** `eka-app/src/main/resources/db/migration/`  
**Database:** PostgreSQL 16 with pgvector extension

---

## Entity-Relationship Diagram

```mermaid
erDiagram
    users {
        uuid id PK
        varchar email UK "NOT NULL"
        varchar name
        varchar role "DEFAULT 'DEVELOPER'"
        varchar provider
        varchar team_name
        timestamptz created_at "DEFAULT now()"
    }

    sources {
        uuid id PK
        varchar name "NOT NULL"
        varchar type "NOT NULL"
        text url
        jsonb config
        uuid owner_id FK
        timestamptz created_at
    }

    documents {
        uuid id PK
        uuid source_id FK "ON DELETE CASCADE"
        text title
        text content
        text file_path
        varchar file_type
        varchar language
        varchar content_hash UK
        varchar ingestion_status "DEFAULT 'PENDING'"
        varchar repository
        varchar team_name
        text api_name
        timestamptz ingested_at
        timestamptz created_at
    }

    document_chunks {
        uuid id PK
        uuid document_id FK "ON DELETE CASCADE"
        text content "NOT NULL"
        vector embedding "(1536)"
        int chunk_index
        varchar repository
        varchar branch
        text file_path
        varchar language
        text section
        text api_name
        varchar team_name
        text service
        varchar version
        varchar owner
        text[] tags
        timestamptz created_at
    }

    conversations {
        uuid id PK
        uuid user_id FK
        text title
        timestamptz created_at
        timestamptz updated_at
    }

    messages {
        uuid id PK
        uuid conversation_id FK "ON DELETE CASCADE"
        varchar role "NOT NULL"
        text content "NOT NULL"
        jsonb citations
        int tokens_used
        int latency_ms
        timestamptz created_at
    }

    feedback {
        uuid id PK
        uuid message_id FK
        uuid user_id FK
        smallint rating
        text comment
        timestamptz created_at
    }

    prompt_templates {
        uuid id PK
        varchar name UK "NOT NULL"
        varchar intent
        text template "NOT NULL"
        int version "DEFAULT 1"
        boolean active "DEFAULT true"
        timestamptz created_at
    }

    failed_jobs {
        uuid id PK
        uuid source_id FK
        jsonb event_json
        text error
        int retry_count "DEFAULT 0"
        timestamptz created_at
    }

    reranker_signals {
        uuid id PK
        text query "NOT NULL"
        uuid[] chunk_ids "NOT NULL"
        uuid clicked_chunk_id
        smallint rating
        boolean implicit "DEFAULT false"
        timestamptz created_at
    }

    source_teams {
        uuid id PK
        uuid source_id FK "ON DELETE CASCADE"
        varchar team_name "NOT NULL"
        timestamptz created_at
    }

    %% Relationships
    users ||--o{ conversations : "has"
    users ||--o{ feedback : "submits"
    users ||--o{ sources : "owns"
    sources ||--o{ documents : "contains"
    sources ||--o{ failed_jobs : "has errors"
    sources ||--o{ source_teams : "assigned to"
    documents ||--o{ document_chunks : "chunked into"
    conversations ||--o{ messages : "contains"
    messages ||--o{ feedback : "receives"
```

---

## Table Details

### users

| Column     | Type         | Constraints                   | Description                    |
|------------|--------------|-------------------------------|--------------------------------|
| id         | UUID         | PK, DEFAULT gen_random_uuid() | Primary key                    |
| email      | VARCHAR(255) | UNIQUE, NOT NULL              | User email                     |
| name       | VARCHAR(255) |                               | Display name                   |
| role       | VARCHAR(50)  | DEFAULT 'DEVELOPER'           | ADMIN / DEVELOPER / READ_ONLY  |
| provider   | VARCHAR(50)  |                               | Auth provider (google, github) |
| team_name  | VARCHAR(255) |                               | Team for data isolation (V6)   |
| created_at | TIMESTAMPTZ  | DEFAULT now()                 | Creation timestamp             |

### sources

| Column     | Type         | Constraints    | Description                                                   |
|------------|--------------|----------------|---------------------------------------------------------------|
| id         | UUID         | PK             | Primary key                                                   |
| name       | VARCHAR(255) | NOT NULL       | Source display name                                           |
| type       | VARCHAR(50)  | NOT NULL       | GITHUB, GITLAB, CONFLUENCE, JIRA, PDF, MARKDOWN, SWAGGER, WEB |
| url        | TEXT         |                | Source URL                                                    |
| config     | JSONB        |                | Type-specific configuration                                   |
| owner_id   | UUID         | FK → users(id) | Source owner                                                  |
| created_at | TIMESTAMPTZ  |                | Creation timestamp                                            |

### documents

| Column           | Type         | Constraints                        | Description                          |
|------------------|--------------|------------------------------------|--------------------------------------|
| id               | UUID         | PK                                 | Primary key                          |
| source_id        | UUID         | FK → sources(id) ON DELETE CASCADE | Parent source                        |
| title            | TEXT         |                                    | Document title                       |
| content          | TEXT         |                                    | Full document content                |
| file_path        | TEXT         |                                    | File path within source              |
| file_type        | VARCHAR(50)  |                                    | File extension                       |
| language         | VARCHAR(50)  |                                    | Programming language                 |
| content_hash     | VARCHAR(64)  | UNIQUE                             | SHA-256 deduplication hash           |
| ingestion_status | VARCHAR(50)  | DEFAULT 'PENDING'                  | PENDING / PROCESSING / DONE / FAILED |
| repository       | VARCHAR(255) |                                    | Repository name (V4)                 |
| api_name         | TEXT         |                                    | API endpoint name (V4)               |
| ingested_at      | TIMESTAMPTZ  |                                    | When ingestion completed             |
| created_at       | TIMESTAMPTZ  |                                    | Creation timestamp                   |

### document_chunks

| Column      | Type         | Constraints                          | Description              |
|-------------|--------------|--------------------------------------|--------------------------|
| id          | UUID         | PK                                   | Primary key              |
| document_id | UUID         | FK → documents(id) ON DELETE CASCADE | Parent document          |
| content     | TEXT         | NOT NULL                             | Chunk content            |
| embedding   | vector(1536) |                                      | pgvector embedding       |
| chunk_index | INT          |                                      | Position in document     |
| repository  | VARCHAR(255) |                                      | Repository context       |
| branch      | VARCHAR(100) |                                      | Git branch               |
| file_path   | TEXT         |                                      | Source file path         |
| language    | VARCHAR(50)  |                                      | Language tag             |
| section     | TEXT         |                                      | Heading/function name    |
| api_name    | TEXT         |                                      | API operation ID         |
| service     | TEXT         |                                      | Service name             |
| version     | VARCHAR(50)  |                                      | API version              |
| owner       | VARCHAR(255) |                                      | Owner identifier         |
| tags        | TEXT[]       |                                      | PostgreSQL array of tags |
| created_at  | TIMESTAMPTZ  |                                      | Creation timestamp       |

**Indexes:**

- `idx_chunks_embedding` — IVFFlat with 100 lists, `vector_cosine_ops`
- `idx_chunks_fts` — GIN on `to_tsvector('english', content)`

### conversations

| Column     | Type        | Constraints    | Description           |
|------------|-------------|----------------|-----------------------|
| id         | UUID        | PK             | Primary key           |
| user_id    | UUID        | FK → users(id) | Conversation owner    |
| title      | TEXT        |                | Conversation title    |
| created_at | TIMESTAMPTZ |                | Creation timestamp    |
| updated_at | TIMESTAMPTZ |                | Last update timestamp |

### messages

| Column          | Type        | Constraints                              | Description               |
|-----------------|-------------|------------------------------------------|---------------------------|
| id              | UUID        | PK                                       | Primary key               |
| conversation_id | UUID        | FK → conversations(id) ON DELETE CASCADE | Parent conversation       |
| role            | VARCHAR(20) | NOT NULL                                 | 'user' or 'assistant'     |
| content         | TEXT        | NOT NULL                                 | Message content           |
| citations       | JSONB       |                                          | Source citations from RAG |
| tokens_used     | INT         |                                          | Token count               |
| latency_ms      | INT         |                                          | Response latency          |
| created_at      | TIMESTAMPTZ |                                          | Creation timestamp        |

### feedback

| Column     | Type        | Constraints       | Description        |
|------------|-------------|-------------------|--------------------|
| id         | UUID        | PK                | Primary key        |
| message_id | UUID        | FK → messages(id) | Target message     |
| user_id    | UUID        | FK → users(id)    | Feedback author    |
| rating     | SMALLINT    | DEFAULT 0         | Rating (0-5)       |
| comment    | TEXT        |                   | Optional comment   |
| created_at | TIMESTAMPTZ |                   | Creation timestamp |

### prompt_templates

| Column     | Type         | Constraints      | Description                               |
|------------|--------------|------------------|-------------------------------------------|
| id         | UUID         | PK               | Primary key                               |
| name       | VARCHAR(255) | UNIQUE, NOT NULL | Template name                             |
| intent     | VARCHAR(100) |                  | Intent enum (CODE_QUERY, API_QUERY, etc.) |
| template   | TEXT         | NOT NULL         | Prompt template content                   |
| version    | INT          | DEFAULT 1        | Version for canary testing                |
| active     | BOOLEAN      | DEFAULT true     | Active flag                               |
| created_at | TIMESTAMPTZ  |                  | Creation timestamp                        |

### failed_jobs

| Column      | Type        | Constraints      | Description            |
|-------------|-------------|------------------|------------------------|
| id          | UUID        | PK               | Primary key            |
| source_id   | UUID        | FK → sources(id) | Failed source          |
| event_json  | JSONB       |                  | Original event payload |
| error       | TEXT        |                  | Error message          |
| retry_count | INT         | DEFAULT 0        | Retry attempts         |
| created_at  | TIMESTAMPTZ |                  | Creation timestamp     |

### reranker_signals

| Column           | Type        | Constraints   | Description                           |
|------------------|-------------|---------------|---------------------------------------|
| id               | UUID        | PK            | Primary key                           |
| query            | TEXT        | NOT NULL      | User query                            |
| chunk_ids        | UUID[]      | NOT NULL      | Candidate chunk IDs                   |
| clicked_chunk_id | UUID        |               | Clicked (relevant) chunk              |
| rating           | SMALLINT    |               | Explicit rating                       |
| implicit         | BOOLEAN     | DEFAULT false | true = click, false = explicit rating |
| created_at       | TIMESTAMPTZ |               | Creation timestamp                    |

### source_teams

| Column     | Type         | Constraints                        | Description        |
|------------|--------------|------------------------------------|--------------------|
| id         | UUID         | PK                                 | Primary key        |
| source_id  | UUID         | FK → sources(id) ON DELETE CASCADE | Target source      |
| team_name  | VARCHAR(255) | NOT NULL                           | Team name          |
| created_at | TIMESTAMPTZ  |                                    | Creation timestamp |

**Index:** `idx_source_teams_team_name` on `team_name`

---

## Migration History

| Version | Description |
|---------|-------------|
| V1 | Initial schema — core tables + pgvector |
| V2 | Prompt templates |
| V3 | Failed jobs / DLQ |
| V4 | Document metadata (repository, api_name) |
| V5 | Reranker signals |
| V6 | Source teams, user team_name |
| V7 | Team name on document_chunks + documents |

---

## Neo4j Graph Schema (eka-graph)

When Graph RAG is enabled (`eka.graph.enabled: true`), entities are stored in Neo4j.

### Node Label: `KnowledgeNode`

| Property | Type | Description |
|----------|------|-------------|
| id | String (PK) | `node_{uuid}` |
| label | String | Entity name (e.g., `InvoiceService`) |
| type | String | CLASS, FUNCTION, API, IMPORT |
| sourceChunkId | String | FK to `document_chunks.id` |
| filePath | String | Source file path |
| repository | String | Source repository |

### Relationship Type: `RELATES_TO`

| Direction | Semantics |
|-----------|-----------|
| OUTGOING | Source entity → related entity |

Relationship inference rules:

- `EXTENDS` — `class Foo extends Bar` → `Foo -[:RELATES_TO]-> Bar`
- `IMPLEMENTS` — `class Foo implements Bar` → `Foo -[:RELATES_TO]-> Bar`
- `CALLS` — `foo.bar()` → caller `foo` -[:RELATES_TO]-> callee `bar`

### Indices (Neo4j)

```cypher
CREATE INDEX knowledge_node_label IF NOT EXISTS FOR (n:KnowledgeNode) ON (n.label);
CREATE INDEX knowledge_node_filepath IF NOT EXISTS FOR (n:KnowledgeNode) ON (n.filePath);
```
