# EKA Backend — Architecture Overview

**Engineering Knowledge Assistant** is a multi-module Spring Boot 3.5 platform that ingests knowledge from diverse
sources, indexes them with vector embeddings + full-text search, and provides LLM-powered chat and AI features.

---

## System Architecture

```mermaid
flowchart TB
    subgraph Clients
        UI[Web UI]
        CLI[CLI Client]
    end

    subgraph "eka-web [REST Layer]"
        Chat[Chat Controller]
        Search[Search Controller]
        AI[AI Feature Controllers]
        Admin[Admin Controllers]
        Feedback[Feedback Controller]
    end

    subgraph "eka-auth [Auth Layer]"
        OAuth[OAuth2/OIDC Login]
        JWT[JWT Auth Filter]
        RateLimit[Rate Limiting]
    end

    subgraph "eka-chat [Chat Engine]"
        Intent[Intent Detector]
        Rewriter[Query Rewriter]
        Context[Context Builder]
        Prompt[Prompt Builder]
        Router[LLM Router]
        Citation[Citation Extractor]
        ConvSvc[Conversation Service]
        CacheSvc[Conversation Cache]
        AiFeat[AI Feature Service]
        PromptTmpl[Prompt Template Service]
    end

    subgraph "eka-retrieval [Search Engine]"
        Retrieve[Retrieval Service]
        VectorSearch[Vector Search Repository]
        FtsSearch[FTS Search Repository]
        Reranker[Cohere Reranking Adapter]
        MetaFilter[Metadata Filter Builder]
    end

    subgraph "eka-graph [Knowledge Graph]"
        GraphAdapter[Graph Adapter]
        EntityExtractor[Entity Extractor]
        Neo4j[(Neo4j)]
    end

    subgraph "eka-ingestion [Ingestion Pipeline]"
        ConnFactory[Connector Factory]
        GitHub[GitHub Connector]
        GitLab[GitLab Connector]
        Confl[Confluence Connector]
        Jira[Jira Connector]
        PDF[PDF Connector]
        Swagger[Swagger Connector]
        Web[Web Connector]
        MD[Markdown Connector]
        Chunking[Chunking Service]
        CodeSplit[Code-Aware Splitter]
        HeadingSplit[Heading-Aware Splitter]
        Enricher[Metadata Enricher]
        KafkaCon[Ingestion Consumer]
        KafkaPub[Ingestion Publisher]
        KafkaDLQ[DLQ Consumer]
        VecWriter[Vector Store Writer]
    end

    subgraph "eka-embedding [Embeddings]"
        EmbedSvc[Embedding Service]
        OpenAIEmb[OpenAI Embedding Adapter]
        VoyageEmb[Voyage Embedding Adapter]
        EmbedCache[Embedding Cache]
    end

    subgraph "Infrastructure"
        PG[(PostgreSQL + pgvector)]
        Redis[(Redis)]
        Kafka[Kafka Broker]
        Jaeger[Jaeger / OTLP]
    end

    subgraph "eka-common [Shared Domain]"
        Models[Domain Models]
        DTOs[DTOs]
        Enums[Enums]
        Ports[Port Interfaces]
    end

    subgraph "ekternal LLM"
        Claude[Anthropic Claude]
        GPT[OpenAI GPT]
        Ollama[Ollama]
        Cohere[Cohere Reranker]
    end

    UI --> Chat
    UI --> Search
    UI --> AI
    UI --> Admin
    CLI --> Chat
    CLI --> Search

    Chat --> Intent
    Chat --> Rewriter
    Chat --> Context
    Chat --> Prompt
    Chat --> Router
    Chat --> Citation
    Chat --> ConvSvc
    Chat --> CacheSvc
    Chat --> Retrieve
    Prompt --> PromptTmpl

    Router --> Claude
    Router --> GPT
    Router --> Ollama

    Search --> Retrieve
    Retrieve --> VectorSearch
    Retrieve --> FtsSearch
    Retrieve --> Reranker
    Retrieve --> MetaFilter
    Retrieve --> EmbedSvc
    Reranker --> Cohere

    EmbedSvc --> OpenAIEmb
    EmbedSvc --> VoyageEmb
    EmbedSvc --> EmbedCache

    Admin --> KafkaPub
    KafkaPub --> Kafka
    Kafka --> KafkaCon
    KafkaCon --> ConnFactory
    ConnFactory --> GitHub
    ConnFactory --> GitLab
    ConnFactory --> Confl
    ConnFactory --> Jira
    ConnFactory --> PDF
    ConnFactory --> Swagger
    ConnFactory --> Web
    ConnFactory --> MD
    KafkaCon --> Chunking
    KafkaCon --> Enricher
    KafkaCon --> EmbedSvc
    KafkaCon --> VecWriter
    KafkaCon --> GraphAdapter
    GraphAdapter --> EntityExtractor
    GraphAdapter --> Neo4j
    Kafka --> KafkaDLQ

    VecWriter --> PG
    VectorSearch --> PG
    FtsSearch --> PG
    Retrieve -.-> GraphAdapter
    ConvSvc --> PG
    EmbedCache --> Redis
    CacheSvc --> Redis
    RateLimit --> Redis

    Jaeger -.-> |Trace Export| Chat
    Jaeger -.-> |Trace Export| KafkaCon
    Jaeger -.-> |Trace Export| Retrieve

    OAuth --> JWT
    JWT --> RateLimit

    %% Connections to shared domain
    Chat -.-> DTOs
    Retrieve -.-> DTOs
    KafkaCon -.-> Models
    Models --> PG
    DTOs --> Chat
    DTOs --> Search
```

---

## Module Dependency Graph

```mermaid
flowchart LR
    App[eka-app<br/>Bootable JAR]
    Web[eka-web<br/>REST Controllers]
    Chat[eka-chat<br/>Chat & AI Features]
    Retrieval[eka-retrieval<br/>Search & Reranking]
    Ingestion[eka-ingestion<br/>Source Connectors & Chunking]
    Graph[eka-graph<br/>Knowledge Graph]
    Embedding[eka-embedding<br/>Vector Embeddings]
    Auth[eka-auth<br/>OAuth2 & JWT]
    Common[eka-common<br/>Shared Domain]
    Test[eka-test<br/>Integration Tests]

    App --> Web
    App --> Chat
    App --> Retrieval
    App --> Ingestion
    App --> Embedding
    App --> Auth
    App --> Common

    Web --> Chat
    Web --> Retrieval
    Web --> Ingestion
    Web --> Auth
    Web --> Common

    Chat --> Retrieval
    Chat --> Embedding
    Chat --> Common

    Retrieval --> Embedding
    Retrieval --> Common

    Ingestion --> Embedding
    Ingestion --> Graph
    Ingestion --> Common

    Retrieval --> Graph

    Graph --> Common

    Embedding --> Common

    Auth --> Common

    Test --> Web
    Test --> Chat
    Test --> Retrieval
    Test --> Ingestion
    Test --> Embedding
    Test --> Auth
    Test --> Common
    Test --> App
```

---

## Technology Stack

| Layer          | Technology                                    | Purpose                                       |
|----------------|-----------------------------------------------|-----------------------------------------------|
| **Runtime**    | Java 25, Spring Boot 3.5.0                    | Application framework                         |
| **API**        | Spring WebFlux                                | Reactive REST + SSE streaming                 |
| **Database**   | PostgreSQL 16 + pgvector                      | Relational + vector embeddings                |
| **Cache**      | Redis 7                                       | Session cache, embedding cache, rate limiting |
| **Messaging**  | Kafka                                         | Async ingestion pipeline                      |
| **Search**     | pgvector ANN (IVFFlat) + PostgreSQL FTS (GIN) | Hybrid vector + keyword search                |
| **Auth**       | OAuth2/OIDC + JWT (RSA-256)                   | Authentication & authorization                |
| **LLM**        | Anthropic Claude, OpenAI GPT, Ollama          | AI chat & features                            |
| **Embeddings** | OpenAI text-embedding-3-large, Voyage AI      | Vector embeddings                             |
| **Reranking**  | Cohere rerank-english-v3.0                    | Search result reranking                       |
| **Tracing**    | OpenTelemetry + Jaeger                        | Distributed tracing                           |
| **Metrics**    | Micrometer + Prometheus                       | Application metrics                           |
| **Testing**    | JUnit 5, Testcontainers, WireMock             | Integration & unit tests                      |
| **Build**      | Gradle 8.x, JDK 25                            | Build & dependency management                 |
| **Container**  | Eclipse Temurin 25, Docker                    | Deployment                                    |

---

## Key Architectural Patterns

1. **Hexagonal Architecture** — Domain ports (`EmbeddingPort`, `LlmPort`, `RerankingPort`) in `eka-common` with
   infrastructure adapters in respective modules
2. **Event-Driven Ingestion** — Kafka-based async pipeline decouples ingestion request from processing
3. **RAG (Retrieval-Augmented Generation)** — Chat queries retrieve relevant chunks before LLM generation
4. **Hybrid Search** — Combines vector similarity (ANN) + full-text search (FTS) with reciprocal rank fusion
5. **Caching Pyramid** — Multi-layer cache (embedding cache → search cache → conversation cache → prompt cache)
6. **SSE Streaming** — Real-time chat responses and ingestion status via Server-Sent Events
7. **Dead Letter Queue** — Failed ingestion jobs land in DLQ for manual retry

---

## Ports

| Service         | Port                | Protocol |
|-----------------|---------------------|----------|
| Application API | 8080                | HTTP     |
| PostgreSQL      | 5432 (configurable) | TCP      |
| Redis           | 6379 (configurable) | TCP      |
| Kafka           | 9092 (configurable) | TCP      |
| Jaeger (OTLP)   | 4318 (configurable) | HTTP     |

---

## Migration Scripts

The schema is versioned with Flyway in `eka-app/src/main/resources/db/migration/`:

- `V1__initial_schema.sql` — Core tables with pgvector extension
- `V2__prompt_templates.sql` — Prompt templates table + seed data
- `V3__failed_jobs.sql` — Dead letter queue table
- `V4__add_document_metadata.sql` — Additional document columns
- `V5__reranker_signals.sql` — Relevance feedback table
- `V6__source_teams.sql` — Multi-tenant team access
- `V7__add_team_name_to_chunks.sql` — Team name on document_chunks for tenant isolation
