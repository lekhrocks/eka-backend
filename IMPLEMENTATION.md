# Engineering Knowledge Assistant (EKA) — Implementation Document

> AI-powered engineering assistant that understands APIs, codebases, architecture,
> documentation, and production systems.
> Think of it as **GitHub Copilot + Confluence AI + Swagger UI + Internal Search**.

---

## Table of Contents

1. [Project Overview](#1-project-overview)
2. [Tech Stack](#2-tech-stack)
3. [System Architecture](#3-system-architecture)
4. [Module Breakdown](#4-module-breakdown)
5. [Gradle Build Structure](#5-gradle-build-structure)
6. [Kafka Integration](#6-kafka-integration)
7. [Data Model](#7-data-model)
8. [Document Ingestion Pipeline](#8-document-ingestion-pipeline)
9. [AI & RAG Pipeline](#9-ai--rag-pipeline)
10. [Search Strategy](#10-search-strategy)
11. [API Design](#11-api-design)
12. [Authentication & Authorization](#12-authentication--authorization)
13. [Frontend Architecture](#13-frontend-architecture)
14. [Caching Strategy](#14-caching-strategy)
15. [Observability & Monitoring](#15-observability--monitoring)
16. [Deployment](#16-deployment)
17. [Phase-wise Implementation Plan](#17-phase-wise-implementation-plan)
18. [Directory Structure](#18-directory-structure)

---

## 1. Project Overview

### Goal

Build an internal engineering assistant that lets developers query across:

- Source code repositories (GitHub / GitLab)
- API specifications (Swagger / OpenAPI)
- Architecture documents (Confluence / Markdown / PDF)
- Issue trackers (Jira)
- Production logs and error traces

### Core Capabilities

| Category | Capability |
|---|---|
| Code Intelligence | Explain code, find usages, summarize repositories |
| API Intelligence | Explain APIs, find endpoints, generate clients/Postman |
| Architecture Q&A | Explain flows, generate sequence diagrams |
| Document Q&A | Grounded answers with citations |
| Developer Tools | Generate tests, review PRs, suggest refactoring |
| Log Analysis | Explain stack traces, suggest fixes |

### Deployment Model

- **Backend:** Single Spring Boot application, Gradle multi-module project
- **Frontend:** Single React + Vite application
- **Infrastructure:** PostgreSQL (pgvector), Redis, Kafka — all containerised

---

## 2. Tech Stack

### Backend

| Layer | Technology | Version | Reason |
|---|---|---|---|
| Language | Java | 25 | Virtual threads, modern language features |
| Framework | Spring Boot | 3.5 | Enterprise-ready, reactive support |
| Build Tool | Gradle (Groovy DSL) | 8.x | Faster builds, familiar syntax, clean multi-module config |
| Reactive Layer | Spring WebFlux | 3.5 | Non-blocking I/O, SSE streaming |
| Security | Spring Security + JWT | 6.x | OAuth2, RBAC |
| AI Framework | Spring AI | 1.x | Native Spring, multi-LLM, abstracts providers |
| ORM | Spring Data JPA | 3.x | PostgreSQL access |
| Messaging | Apache Kafka | 3.x | Async ingestion pipeline, event-driven |
| Vector DB | PostgreSQL + pgvector | 16+ | No extra infra, metadata filtering, SQL joins |
| Cache | Redis | 7.x | Sessions, embeddings, rate limiting, chat history |

### AI & LLM

| Component | Technology | Notes |
|---|---|---|
| AI Orchestration | Spring AI | Abstracts all LLM providers |
| Primary LLM | Claude 3.5 / GPT-5 | Configurable via `application.yml` |
| Fallback LLM | Ollama (local) | Air-gapped / cost control |
| Embedding Model | text-embedding-3-large | OpenAI or Voyage AI |
| Reranking | Cohere Rerank | Improves retrieval precision |

### Frontend

| Layer | Technology | Reason |
|---|---|---|
| Framework | React 18 + TypeScript | Type safety, ecosystem |
| Build Tool | Vite | Fast HMR, lightweight |
| UI Library | Mantine v7 | Component-rich, familiar |
| State / Data | TanStack Query v5 | Server state, background refetch |
| Code Editor | Monaco Editor | VSCode-like code rendering |
| Flow Diagrams | React Flow | Architecture visualization |
| Charts | Recharts | Observability dashboards |
| Streaming | Fetch API + ReadableStream | SSE token streaming |


---

## 3. System Architecture

```
┌──────────────────────────────────────────────────────────┐
│                      React UI (Vite)                     │
│         Chat  │  Search  │  Admin  │  Source Viewer      │
└──────────────────────────┬───────────────────────────────┘
                           │  REST / SSE
               ┌───────────▼──────────────────────┐
               │       eka-backend                 │
               │       (Spring Boot 3.4.x)         │
               │                                   │
               │  ┌─────────────────────────────┐  │
               │  │  eka-web  (controllers/SSE)  │  │
               │  ├─────────────────────────────┤  │
               │  │  eka-chat                   │  │
               │  │  eka-retrieval              │  │
               │  │  eka-ingestion              │  │
               │  │  eka-embedding              │  │
               │  │  eka-auth                   │  │
               │  ├─────────────────────────────┤  │
               │  │  eka-common  (models/ports)  │  │
               │  └─────────────────────────────┘  │
               └──────────┬──────────┬─────────────┘
                          │          │
             ┌────────────┼──────────┼────────────┐
             ▼            ▼          ▼             ▼
        PostgreSQL       Redis     Kafka       OpenAI /
       (pgvector +    (cache /   (ingestion   Anthropic /
        metadata)    sessions /   pipeline)    Ollama
                    rate limit)

Kafka Async Path (ingestion):

  POST /admin/sources/{id}/sync
       │
       ▼
  eka-ingestion → produce → eka.ingestion.requests
                                  │
                                  ▼
                    KafkaConsumer (eka-ingestion)
                          │
                          ├── Connector (GitHub / Swagger / PDF …)
                          ├── Extractor + Chunker
                          ├── eka-embedding → OpenAI + Redis cache
                          ├── pgvector writer
                          └── produce → eka.ingestion.status
                                            │
                                            ▼
                                  Admin UI polls /status
                                  (or consumes SSE feed)

  On failure → eka.ingestion.dlq  (dead letter queue)
```

---

## 4. Module Breakdown

The backend is a **single Spring Boot application** composed of 8 Gradle sub-modules.
All modules share the same JVM process — no network calls between them.
Module boundaries enforce separation of concerns and keep the upgrade path to microservices open.

### Dependency Graph

```
eka-app  (entry point — wires everything)
  └── eka-web      → eka-chat, eka-retrieval, eka-ingestion, eka-auth, eka-common
        ├── eka-chat      → eka-retrieval, eka-embedding, eka-common
        ├── eka-retrieval → eka-embedding, eka-graph, eka-common
        ├── eka-ingestion → eka-embedding, eka-graph, eka-common
        ├── eka-graph     → eka-common
        ├── eka-embedding → eka-common
        └── eka-auth      → eka-common
              └── eka-common  (no dependencies — pure domain)
```

### 4.1 eka-common

Pure domain layer. No Spring beans, no I/O, no external dependencies.

```
com.eka.common/
├── model/
│   ├── User.java             — JPA entity
│   ├── Source.java           — ingestion source entity
│   ├── Document.java         — raw document entity
│   ├── DocumentChunk.java    — chunk + pgvector embedding entity
│   ├── Conversation.java     — conversation entity
│   ├── Message.java          — chat message entity
│   └── Feedback.java
├── dto/
│   ├── ChatRequest.java
│   ├── ChatResponse.java
│   ├── SearchRequest.java
│   ├── SearchResult.java
│   ├── ChunkResult.java
│   └── IngestionStatusDto.java
├── port/
│   ├── LlmPort.java          — interface: stream(prompt) → Flux<String>
│   ├── EmbeddingPort.java    — interface: embed(text) → float[]
│   └── RerankingPort.java    — interface: rerank(query, chunks) → List<ChunkResult>
├── enums/
│   ├── Intent.java           — CODE_QUERY | API_QUERY | ARCHITECTURE_QUERY | LOG_ANALYSIS | DOCUMENT_QA | GENERAL
│   ├── Role.java             — ADMIN | DEVELOPER | READ_ONLY
│   └── IngestionStatus.java  — PENDING | PROCESSING | DONE | FAILED
└── config/
    └── JacksonConfig.java
```

### 4.2 eka-auth

JWT issuance, OAuth2 (Google + GitHub), Spring Security filter chain, RBAC.

```
com.eka.auth/
├── SecurityConfig.java       — SecurityWebFilterChain, route authorization rules
├── JwtService.java           — sign / validate RS256 JWT
├── JwtAuthFilter.java        — WebFilter: extract JWT from Authorization header
├── OAuth2UserService.java    — map OAuth2 profile → User entity
└── UserService.java          — create/update user on first login
```

### 4.3 eka-embedding

Calls the embedding model (OpenAI / Voyage AI). Caches by SHA-256 content hash in Redis.
Used by both `eka-chat` (query embedding) and `eka-ingestion` (chunk embedding).

```
com.eka.embedding/
├── EmbeddingService.java     — implements EmbeddingPort; checks cache before calling API
├── EmbeddingCacheAdapter.java — Redis cache: get/set by content hash
└── OpenAiEmbeddingAdapter.java — Spring AI EmbeddingModel wrapper
```

### 4.4 eka-retrieval

Hybrid search: semantic (pgvector ANN) + keyword (PostgreSQL FTS) → RRF merge → Cohere rerank.
Serves both the chat path (top-8 context chunks) and the UI search path (paginated results).

```
com.eka.retrieval/
├── RetrievalService.java     — orchestrates hybrid search, exposes retrieve() and search()
├── VectorSearchRepository.java  — Spring Data: pgvector cosine similarity queries
├── KeywordSearchRepository.java — Spring Data: ts_vector full-text queries
├── HybridResultMerger.java   — Reciprocal Rank Fusion (RRF) scoring
├── MetadataFilterBuilder.java — dynamic filter construction from SearchRequest
└── CohereRerankAdapter.java  — implements RerankingPort
```

### 4.5 eka-chat

Orchestrates the full RAG loop. Handles SSE streaming, intent detection, context assembly, prompt building, LLM invocation, conversation persistence.

```
com.eka.chat/
├── ChatService.java          — main orchestrator: intent → retrieve → build → stream → persist
├── IntentDetector.java       — rule-based + LLM classification → Intent enum
├── QueryRewriter.java        — HyDE / step-back prompting to expand query
├── ContextBuilder.java       — dedup chunks, enforce token budget, attach source links
├── PromptBuilder.java        — assembles system + intent template + context + user message
├── CitationExtractor.java    — maps LLM response spans back to source chunks
├── ConversationService.java  — CRUD for conversations and messages
└── LlmAdapter.java           — implements LlmPort; Spring AI ChatClient, streams Flux<String>
```

Prompt templates are stored in the `prompt_templates` DB table and loaded at runtime.
The `IntentDetector` first tries fast regex rules; falls back to a lightweight LLM call if ambiguous.

### 4.6 eka-ingestion

Document pipeline: connector → extract → chunk → enrich → embed → store.
Fully async via Kafka. Each step is a Kafka consumer/producer stage.

```
com.eka.ingestion/
├── api/
│   └── IngestionPublisher.java   — publishes IngestionRequestEvent to Kafka
├── pipeline/
│   ├── IngestionConsumer.java    — @KafkaListener on eka.ingestion.requests
│   ├── ChunkingService.java      — RecursiveChar / CodeAware / HeadingAware splitters
│   ├── MetadataEnricher.java     — attaches repo, branch, language, section tags
│   ├── VectorStoreWriter.java    — batch-upsert chunks + embeddings to pgvector
│   └── StatusPublisher.java      — publishes IngestionStatusEvent to eka.ingestion.status
├── connector/
│   ├── ConnectorFactory.java     — resolves connector by Source.type
│   ├── GitHubConnector.java
│   ├── GitLabConnector.java
│   ├── SwaggerConnector.java     — OpenAPI 3.x + Swagger 2.0 parser
│   ├── ConfluenceConnector.java
│   ├── JiraConnector.java
│   ├── PdfConnector.java         — Apache Tika + PDFBox
│   └── MarkdownConnector.java
└── dlq/
    └── DlqConsumer.java          — @KafkaListener on eka.ingestion.dlq, logs + alerts
```

### 4.7 eka-graph

Knowledge graph module for Graph RAG — extracts entities from code chunks during ingestion, persists them in Neo4j, and traverses relationships during retrieval to enrich search results with related entities.

```
com.eka.graph/
├── domain/
│   ├── model/
│   │   └── GraphNode.java        — Neo4j @Node entity: label, type (CLASS/FUNCTION/API/IMPORT), relationships
│   └── port/
│       └── GraphRepository.java  — Spring Data Neo4j: search, traversal by label/filePath
├── application/
│   └── service/
│       └── EntityExtractor.java  — Regex-based extraction: classes, methods, functions, API endpoints, imports
│                                  — Relationship inference: EXTENDS, IMPLEMENTS, CALLS
└── infrastructure/
    └── GraphAdapter.java          — Implements GraphContextPort: storeEntities(), findRelated(), findRelatedEntities()
```

Guarded by `eka.graph.enabled: false` — disabled by default. Falls back to no-op when Neo4j is not configured.

### 4.8 eka-web

All REST controllers and SSE endpoints. No business logic — delegates to service modules.

```
com.eka.web/
├── chat/
│   ├── ChatController.java       — POST /api/v1/chat → SSE Flux stream
│   └── ConversationController.java — GET/DELETE /api/v1/conversations/**
├── search/
│   └── SearchController.java     — GET /api/v1/search
├── ai/
│   └── (10 AI feature controllers) — POST /api/v1/ai/**
├── admin/
│   ├── SourceController.java     — CRUD + sync + re-embed /api/v1/admin/sources
│   ├── UserController.java       — /api/v1/admin/users
│   ├── PromptTemplateController.java
│   └── FeedbackAdminController.java — GET /api/v1/admin/feedback/stats
├── feedback/
│   └── FeedbackController.java   — POST /api/v1/messages/{id}/feedback
└── advice/
    └── GlobalExceptionHandler.java — @RestControllerAdvice
```

### 4.9 eka-app

Single entry point. No logic — just `@SpringBootApplication` and top-level `application.yml`.

```
com.eka/
└── EkaApplication.java
```


---

## 5. Gradle Build Structure

> All build files use **Groovy DSL** (`build.gradle` / `settings.gradle`).

### 5.1 Root `settings.gradle`

```groovy
rootProject.name = 'eka-backend'

include(
    'eka-app',
    'eka-web',
    'eka-chat',
    'eka-retrieval',
    'eka-ingestion',
    'eka-embedding',
    'eka-graph',
    'eka-auth',
    'eka-common'
)
```

### 5.2 Root `build.gradle`

```groovy
plugins {
    id 'java'
    id 'org.springframework.boot'     version '3.4.5' apply false
    id 'io.spring.dependency-management' version '1.1.5' apply false
}

// Applied to every subproject
subprojects {
    apply plugin: 'java'
    apply plugin: 'io.spring.dependency-management'

    group   = 'com.eka'
    version = '1.0.0'

    java {
        toolchain {
            languageVersion = JavaLanguageVersion.of(21)
        }
    }

    repositories {
        mavenCentral()
        maven { url 'https://repo.spring.io/milestone' }
    }

    dependencyManagement {
        imports {
            mavenBom 'org.springframework.boot:spring-boot-dependencies:3.4.5'
            mavenBom 'org.springframework.ai:spring-ai-bom:1.0.0'
        }
    }

    dependencies {
        // Lombok across all modules
        compileOnly 'org.projectlombok:lombok'
        annotationProcessor 'org.projectlombok:lombok'
        testImplementation 'org.springframework.boot:spring-boot-starter-test'
    }

    // Only eka-app produces a runnable fat JAR; all others produce plain JARs
    tasks.withType(org.springframework.boot.gradle.tasks.bundling.BootJar) {
        enabled = false
    }
    jar {
        enabled = true
    }
}
```

### 5.3 `eka-app/build.gradle`

```groovy
plugins {
    id 'org.springframework.boot'
}

// eka-app is the only module that produces the runnable fat JAR
bootJar {
    enabled        = true
    mainClass      = 'com.eka.EkaApplication'
    archiveFileName = 'eka-backend.jar'
}

jar {
    enabled = false
}

dependencies {
    implementation project(':eka-web')
    implementation project(':eka-chat')
    implementation project(':eka-retrieval')
    implementation project(':eka-ingestion')
    implementation project(':eka-embedding')
    implementation project(':eka-auth')
    implementation project(':eka-common')

    implementation 'org.springframework.boot:spring-boot-starter-web'
    implementation 'org.springframework.boot:spring-boot-starter-webflux'
    implementation 'org.springframework.boot:spring-boot-starter-actuator'
}
```

### 5.4 `eka-common/build.gradle`

```groovy
dependencies {
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.postgresql:postgresql'
    implementation 'com.pgvector:pgvector:0.1.4'
    implementation 'com.fasterxml.jackson.core:jackson-databind'
}
```

### 5.5 `eka-auth/build.gradle`

```groovy
dependencies {
    implementation project(':eka-common')
    implementation 'org.springframework.boot:spring-boot-starter-security'
    implementation 'org.springframework.boot:spring-boot-starter-oauth2-client'
    implementation 'org.springframework.boot:spring-boot-starter-webflux'
    implementation 'io.jsonwebtoken:jjwt-api:0.12.5'
    runtimeOnly    'io.jsonwebtoken:jjwt-impl:0.12.5'
    runtimeOnly    'io.jsonwebtoken:jjwt-jackson:0.12.5'
}
```

### 5.6 `eka-embedding/build.gradle`

```groovy
dependencies {
    implementation project(':eka-common')
    implementation 'org.springframework.boot:spring-boot-starter-data-redis-reactive'
    implementation 'org.springframework.ai:spring-ai-openai-spring-boot-starter'
}
```

### 5.7 `eka-retrieval/build.gradle`

```groovy
dependencies {
    implementation project(':eka-common')
    implementation project(':eka-embedding')
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.ai:spring-ai-pgvector-store-spring-boot-starter'
    // Cohere reranking client
    implementation 'com.cohere:cohere-java:1.+'
}
```

### 5.8 `eka-chat/build.gradle`

```groovy
dependencies {
    implementation project(':eka-common')
    implementation project(':eka-retrieval')
    implementation project(':eka-embedding')
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.boot:spring-boot-starter-data-redis-reactive'
    implementation 'org.springframework.ai:spring-ai-anthropic-spring-boot-starter'
    implementation 'org.springframework.ai:spring-ai-openai-spring-boot-starter'
    implementation 'org.springframework.ai:spring-ai-ollama-spring-boot-starter'
}
```

### 5.9 `eka-ingestion/build.gradle`

```groovy
dependencies {
    implementation project(':eka-common')
    implementation project(':eka-embedding')
    implementation 'org.springframework.boot:spring-boot-starter-data-jpa'
    implementation 'org.springframework.kafka:spring-kafka'

    // Document parsing
    implementation 'org.apache.tika:tika-core:2.9.1'
    implementation 'org.apache.tika:tika-parsers-standard-package:2.9.1'
    implementation 'io.swagger.parser.v3:swagger-parser:2.1.21'
    implementation 'com.vladsch.flexmark:flexmark-all:0.64.8'   // Markdown
    implementation 'org.jsoup:jsoup:1.17.2'                     // HTML / Confluence

    // Source connectors
    implementation 'org.kohsuke:github-api:1.321'               // GitHub
    implementation 'org.gitlab4j:gitlab4j-api:6.0.0'            // GitLab
}
```

### 5.10 `eka-graph/build.gradle`

```groovy
dependencies {
    implementation project(':eka-common')
    implementation 'org.springframework.boot:spring-boot-starter-data-neo4j'
    implementation 'io.projectreactor:reactor-core'
    compileOnly 'org.projectlombok:lombok'
    annotationProcessor 'org.projectlombok:lombok'
}
```

### 5.11 `eka-web/build.gradle`

```groovy
dependencies {
    implementation project(':eka-common')
    implementation project(':eka-chat')
    implementation project(':eka-retrieval')
    implementation project(':eka-ingestion')
    implementation project(':eka-auth')
    implementation 'org.springframework.boot:spring-boot-starter-webflux'
    implementation 'org.springframework.boot:spring-boot-starter-validation'
}
```

### 5.11 `eka-app/src/main/resources/application.yml`

```yaml
spring:
  application:
    name: eka-backend

  datasource:
    url: jdbc:postgresql://${DB_HOST:localhost}:5432/eka
    username: ${DB_USER:eka}
    password: ${DB_PASSWORD:secret}

  jpa:
    hibernate:
      ddl-auto: validate          # Flyway owns schema changes
    properties:
      hibernate.dialect: org.hibernate.dialect.PostgreSQLDialect

  flyway:
    enabled: true
    locations: classpath:db/migration

  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: 6379

  kafka:
    bootstrap-servers: ${KAFKA_BOOTSTRAP:localhost:9092}
    producer:
      key-serializer: org.apache.kafka.common.serialization.StringSerializer
      value-serializer: org.springframework.kafka.support.serializer.JsonSerializer
    consumer:
      group-id: eka-ingestion
      auto-offset-reset: earliest
      key-deserializer: org.apache.kafka.common.serialization.StringDeserializer
      value-deserializer: org.springframework.kafka.support.serializer.JsonDeserializer
      properties:
        spring.json.trusted.packages: "com.eka.*"

  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ${GOOGLE_CLIENT_ID}
            client-secret: ${GOOGLE_CLIENT_SECRET}
          github:
            client-id: ${GITHUB_CLIENT_ID}
            client-secret: ${GITHUB_CLIENT_SECRET}

# Spring AI
spring.ai:
  openai:
    api-key: ${OPENAI_API_KEY}
    embedding:
      options:
        model: text-embedding-3-large
  anthropic:
    api-key: ${ANTHROPIC_API_KEY}
    chat:
      options:
        model: claude-3-5-sonnet-20241022
        max-tokens: 4096
  ollama:
    base-url: ${OLLAMA_BASE_URL:http://localhost:11434}

eka:
  jwt:
    private-key: ${JWT_PRIVATE_KEY}   # RS256 PEM
    public-key: ${JWT_PUBLIC_KEY}
    ttl-hours: 24
  llm:
    active-provider: anthropic         # anthropic | openai | ollama
  kafka:
    topics:
      ingestion-requests: eka.ingestion.requests
      ingestion-status: eka.ingestion.status
      ingestion-dlq: eka.ingestion.dlq

management:
  endpoints:
    web:
      exposure:
        include: health,info,prometheus,metrics
  tracing:
    sampling:
      probability: ${TRACING_SAMPLE_RATE:0.1}
```


---

## 6. Kafka Integration

### 6.1 Topics

| Topic | Producer | Consumer | Purpose |
|---|---|---|---|
| `eka.ingestion.requests` | `IngestionPublisher` (eka-ingestion) | `IngestionConsumer` (eka-ingestion) | Trigger ingestion job per source |
| `eka.ingestion.status` | `StatusPublisher` (eka-ingestion) | `IngestionStatusConsumer` (eka-web) | Stream ingestion progress to admin UI |
| `eka.ingestion.dlq` | Kafka retry mechanism | `DlqConsumer` (eka-ingestion) | Failed jobs — log, alert, manual retry |

### 6.2 Event Schema

```java
// eka-common: com.eka.common.dto

public record IngestionRequestEvent(
    UUID   sourceId,
    String sourceType,   // GITHUB | SWAGGER | PDF …
    String triggeredBy,  // userId
    Instant requestedAt
) {}

public record IngestionStatusEvent(
    UUID    sourceId,
    UUID    documentId,  // null for source-level events
    String  status,      // PROCESSING | DONE | FAILED
    int     totalChunks,
    int     processedChunks,
    String  errorMessage // null on success
) {}
```

### 6.3 Kafka Config Bean

```java
// eka-ingestion: KafkaConfig.java
@Configuration
public class KafkaConfig {

    @Value("${eka.kafka.topics.ingestion-requests}")
    private String requestsTopic;

    @Value("${eka.kafka.topics.ingestion-dlq}")
    private String dlqTopic;

    @Bean
    public NewTopic ingestionRequestsTopic() {
        return TopicBuilder.name(requestsTopic)
            .partitions(6)
            .replicas(1)          // increase to 3 in production
            .config(TopicConfig.RETENTION_MS_CONFIG, "604800000") // 7 days
            .build();
    }

    @Bean
    public NewTopic ingestionDlqTopic() {
        return TopicBuilder.name(dlqTopic)
            .partitions(1)
            .replicas(1)
            .build();
    }
}
```

### 6.4 Producer — IngestionPublisher

```java
// eka-ingestion: IngestionPublisher.java
@Service
@RequiredArgsConstructor
public class IngestionPublisher {

    private final KafkaTemplate<String, IngestionRequestEvent> kafkaTemplate;

    @Value("${eka.kafka.topics.ingestion-requests}")
    private String topic;

    public void publish(Source source, String triggeredBy) {
        var event = new IngestionRequestEvent(
            source.getId(), source.getType().name(),
            triggeredBy, Instant.now()
        );
        kafkaTemplate.send(topic, source.getId().toString(), event)
            .whenComplete((result, ex) -> {
                if (ex != null) log.error("Failed to publish ingestion event", ex);
            });
    }
}
```

### 6.5 Consumer — IngestionConsumer

```java
// eka-ingestion: IngestionConsumer.java
@Component
@RequiredArgsConstructor
@Slf4j
public class IngestionConsumer {

    private final ConnectorFactory      connectorFactory;
    private final ChunkingService       chunkingService;
    private final MetadataEnricher      metadataEnricher;
    private final EmbeddingService      embeddingService;
    private final VectorStoreWriter     vectorStoreWriter;
    private final StatusPublisher       statusPublisher;
    private final DocumentRepository    documentRepository;

    @KafkaListener(
        topics     = "${eka.kafka.topics.ingestion-requests}",
        groupId    = "eka-ingestion",
        concurrency = "3"
    )
    public void consume(IngestionRequestEvent event,
                        Acknowledgment ack) {
        log.info("Processing ingestion for sourceId={}", event.sourceId());
        try {
            var connector = connectorFactory.get(event.sourceType());
            var rawDocs   = connector.fetch(event.sourceId());

            for (var doc : rawDocs) {
                statusPublisher.publish(event.sourceId(), doc.getId(),
                    IngestionStatus.PROCESSING, 0, 0, null);

                var chunks   = chunkingService.chunk(doc);
                var enriched = metadataEnricher.enrich(chunks, doc);

                for (var chunk : enriched) {
                    float[] vector = embeddingService.embed(chunk.getContent());
                    chunk.setEmbedding(vector);
                }

                vectorStoreWriter.upsert(enriched);
                documentRepository.markDone(doc.getId());

                statusPublisher.publish(event.sourceId(), doc.getId(),
                    IngestionStatus.DONE, enriched.size(), enriched.size(), null);
            }
            ack.acknowledge();

        } catch (Exception ex) {
            log.error("Ingestion failed for sourceId={}", event.sourceId(), ex);
            statusPublisher.publish(event.sourceId(), null,
                IngestionStatus.FAILED, 0, 0, ex.getMessage());
            // Do NOT ack — Spring Kafka will route to DLQ after retries
            throw ex;
        }
    }
}
```

### 6.6 Dead Letter Queue Consumer

```java
// eka-ingestion: DlqConsumer.java
@Component
@Slf4j
public class DlqConsumer {

    @KafkaListener(
        topics  = "${eka.kafka.topics.ingestion-dlq}",
        groupId = "eka-dlq-monitor"
    )
    public void consume(ConsumerRecord<String, IngestionRequestEvent> record) {
        log.error("DLQ event received: sourceId={}, headers={}",
            record.key(), record.headers());
        // TODO Phase 4: send alert to Slack / PagerDuty
        // TODO Phase 4: persist to failed_jobs table for manual retry UI
    }
}
```

### 6.7 Retry & DLQ Configuration

```java
// eka-ingestion: KafkaConsumerConfig.java
@Bean
public DefaultErrorHandler errorHandler(KafkaTemplate<?, ?> template) {
    var recoverer = new DeadLetterPublishingRecoverer(template,
        (record, ex) -> new TopicPartition("eka.ingestion.dlq", 0));

    var backoff = new FixedBackOff(2000L, 3L); // 3 retries, 2s apart

    return new DefaultErrorHandler(recoverer, backoff);
}
```

### 6.8 Ingestion Status SSE Feed (eka-web)

The admin UI subscribes to a live status feed over SSE — no polling required.

```java
// eka-web: SourceController.java
@GetMapping(value = "/api/v1/admin/sources/{id}/status/stream",
            produces = MediaType.TEXT_EVENT_STREAM_VALUE)
public Flux<ServerSentEvent<IngestionStatusDto>> streamStatus(
        @PathVariable UUID id) {
    return ingestionStatusSink.asFlux()
        .filter(e -> e.sourceId().equals(id))
        .map(e -> ServerSentEvent.<IngestionStatusDto>builder()
            .event("status")
            .data(IngestionStatusMapper.toDto(e))
            .build());
}
```

```java
// eka-ingestion: IngestionStatusConsumer.java  (bridges Kafka → Sinks.Many)
@KafkaListener(topics = "${eka.kafka.topics.ingestion-status}",
               groupId = "eka-status-bridge")
public void bridge(IngestionStatusEvent event) {
    statusSink.tryEmitNext(event);
}
```


---

## 7. Data Model

### 7.1 PostgreSQL Schema

```sql
-- ================================================================
-- Users
-- ================================================================
CREATE TABLE users (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email      VARCHAR(255) UNIQUE NOT NULL,
    name       VARCHAR(255),
    role       VARCHAR(50) NOT NULL DEFAULT 'DEVELOPER', -- ADMIN | DEVELOPER | READ_ONLY
    provider   VARCHAR(50),                              -- google | github | local
    created_at TIMESTAMPTZ DEFAULT now()
);

-- ================================================================
-- Ingestion Sources
-- ================================================================
CREATE TABLE sources (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(255) NOT NULL,
    type       VARCHAR(50)  NOT NULL, -- GITHUB | GITLAB | SWAGGER | CONFLUENCE | JIRA | PDF | MARKDOWN
    url        TEXT,
    config     JSONB,        -- connector-specific: branch, token ref, space key…
    owner_id   UUID REFERENCES users(id),
    created_at TIMESTAMPTZ DEFAULT now()
);

-- ================================================================
-- Raw Documents (pre-chunking)
-- ================================================================
CREATE TABLE documents (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id        UUID REFERENCES sources(id) ON DELETE CASCADE,
    title            TEXT,
    file_path        TEXT,
    file_type        VARCHAR(50),
    language         VARCHAR(50),
    content_hash     VARCHAR(64) UNIQUE, -- SHA-256; skip re-ingestion if unchanged
    ingestion_status VARCHAR(50) DEFAULT 'PENDING',
    ingested_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ DEFAULT now()
);

-- ================================================================
-- Chunks + pgvector Embeddings
-- ================================================================
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE document_chunks (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id UUID REFERENCES documents(id) ON DELETE CASCADE,
    content     TEXT    NOT NULL,
    embedding   vector(1536),            -- text-embedding-3-large dimension
    chunk_index INT,
    -- filterable metadata
    repository  VARCHAR(255),
    branch      VARCHAR(100),
    file_path   TEXT,
    language    VARCHAR(50),
    section     TEXT,
    api_name    TEXT,
    service     TEXT,
    version     VARCHAR(50),
    owner       VARCHAR(255),
    tags        TEXT[],
    created_at  TIMESTAMPTZ DEFAULT now()
);

-- ANN index for vector similarity search
CREATE INDEX idx_chunks_embedding
    ON document_chunks USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

-- Full-text index for keyword search
CREATE INDEX idx_chunks_fts
    ON document_chunks USING GIN (to_tsvector('english', content));

-- ================================================================
-- Conversations & Messages
-- ================================================================
CREATE TABLE conversations (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID REFERENCES users(id),
    title      TEXT,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE messages (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID REFERENCES conversations(id) ON DELETE CASCADE,
    role            VARCHAR(20) NOT NULL, -- user | assistant | system
    content         TEXT        NOT NULL,
    citations       JSONB,                -- [{chunkId, title, filePath, url, snippet}]
    tokens_used     INT,
    latency_ms      INT,
    created_at      TIMESTAMPTZ DEFAULT now()
);

-- ================================================================
-- Feedback, Prompt Templates, Failed Jobs
-- ================================================================
CREATE TABLE feedback (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID REFERENCES messages(id),
    user_id    UUID REFERENCES users(id),
    rating     SMALLINT,  -- 1–5
    comment    TEXT,
    created_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE prompt_templates (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(255) UNIQUE NOT NULL,
    intent     VARCHAR(100),
    template   TEXT    NOT NULL,
    version    INT     DEFAULT 1,
    active     BOOLEAN DEFAULT true,
    created_at TIMESTAMPTZ DEFAULT now()
);

CREATE TABLE failed_jobs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id    UUID REFERENCES sources(id),
    event_json   JSONB,
    error        TEXT,
    retry_count  INT DEFAULT 0,
    created_at   TIMESTAMPTZ DEFAULT now()
);
```

### 7.2 Redis Key Schema

```
session:{userId}                     TTL 24h   — JWT session hash
chat:{conversationId}:history        TTL 1h    — list of last 20 message JSONs
embedding:{sha256(text)}             TTL 7d    — float[] serialised embedding
search:{sha256(query+filters)}       TTL 10m   — cached search result JSON
ratelimit:{userId}:{endpoint}        TTL 1m    — token bucket counter
template:{templateName}              TTL 1h    — prompt template string
ingestion:status:{sourceId}          TTL 1h    — latest IngestionStatusEvent JSON
```

---

## 8. Document Ingestion Pipeline

### 8.1 End-to-End Flow

```
Admin triggers POST /api/v1/admin/sources/{id}/sync
  │
  ▼
IngestionPublisher → Kafka: eka.ingestion.requests
  │
  ▼  (async)
IngestionConsumer (concurrency=3)
  │
  ├─ ConnectorFactory.get(sourceType)
  │     GitHub / GitLab / Swagger / Confluence / Jira / PDF / Markdown
  │
  ├─ TextExtractor
  │     Tika (PDF/Word) │ JavaParser (Java) │ JSoup (HTML) │ OpenAPI Parser
  │
  ├─ Chunker  (per content type — see table below)
  │
  ├─ MetadataEnricher
  │     repo, branch, commit, language, section, api_name, tags
  │
  ├─ EmbeddingService.embed(chunk.content)
  │     → check Redis cache first (SHA-256 key)
  │     → call OpenAI text-embedding-3-large if cache miss
  │     → cache result for 7 days
  │
  ├─ VectorStoreWriter.upsert(chunks)
  │     INSERT … ON CONFLICT (content_hash) DO UPDATE
  │
  └─ StatusPublisher → Kafka: eka.ingestion.status → SSE feed
```

### 8.2 Chunking Strategy

| Content Type | Splitter | Chunk Size | Overlap |
|---|---|---|---|
| Java / Kotlin | CodeAwareSplitter (method boundary) | ~300 tokens | 30 |
| TypeScript / Python / Go | CodeAwareSplitter (function boundary) | ~300 tokens | 30 |
| OpenAPI / Swagger | EndpointSplitter (one chunk per operation) | ~200 tokens | none |
| Markdown / Confluence | HeadingAwareSplitter (per heading section) | ~400 tokens | 50 |
| PDF / Word | RecursiveCharacterSplitter | ~512 tokens | 64 |
| Jira issues | WholeIssueSplitter (truncated at limit) | ~256 tokens | none |

### 8.3 Content Hash Deduplication

Before embedding, each document computes `SHA-256(rawContent)`. If the hash already exists
in `documents.content_hash`, ingestion skips the document entirely.
This makes re-syncs fast — only new or changed files get re-embedded.

---

## 9. AI & RAG Pipeline

### 9.1 Full Pipeline

```
User Message
  │
  ▼
IntentDetector
  ├── Fast path: regex rules  (e.g. "generate test" → GENERATE_TEST)
  └── Slow path: LLM classify (ambiguous queries)
  │
  ▼
QueryRewriter
  ├── HyDE: generate a hypothetical answer, embed that for retrieval
  └── Step-back: rewrite vague query to a more general form
  │
  ▼
RetrievalService.retrieve(rewrittenQuery, filters, topK=8)
  ├── Semantic: pgvector cosine ANN  → top 20
  ├── Keyword:  PostgreSQL FTS       → top 20
  ├── RRF merge                      → top 40
  └── Cohere rerank                  → top 8
  │
  ▼
ContextBuilder
  ├── Deduplicate overlapping chunks
  ├── Enforce token budget (default 12 000 tokens)
  ├── Prepend conversation summary if session > 10 turns
  └── Attach source URLs for each chunk
  │
  ▼
PromptBuilder
  ├── System prompt (intent-specific template from DB)
  ├── Context block (chunks with file/line citations)
  └── User message
  │
  ▼
LlmAdapter (Spring AI ChatClient — streaming)
  ├── Active provider: Claude / GPT-5 / Ollama
  └── Flux<String> token stream → SSE to client
  │
  ▼
CitationExtractor
  └── Map answer spans → source chunks → citations[]
```

### 9.2 Intent → Prompt Template Mapping

| Intent | System Prompt Focus |
|---|---|
| `CODE_QUERY` | Expert software engineer; cite file + class; admit uncertainty |
| `API_QUERY` | API documentation expert; include endpoint, method, schema, examples |
| `ARCHITECTURE_QUERY` | Solutions architect; explain design; offer Mermaid diagram |
| `LOG_ANALYSIS` | Production engineer; root cause + fix; reference source files |
| `DOCUMENT_QA` | Technical writer; grounded answer; cite doc + section |
| `GENERATE_TEST` | QA engineer; generate JUnit 5 / Jest tests with mocks |
| `GENERATE_CLIENT` | SDK developer; generate typed Java / Python / TypeScript client |
| `PR_REVIEW` | Senior reviewer; security, performance, style, test coverage |

### 9.3 Citation Response Format

```json
{
  "answer": "The invoice is created in InvoiceService.java …",
  "citations": [
    {
      "chunkId":    "uuid",
      "title":      "InvoiceService.java",
      "filePath":   "src/main/java/com/example/InvoiceService.java",
      "repository": "billing-service",
      "snippet":    "public Invoice createInvoice(InvoiceRequest req) {",
      "url":        "https://github.com/org/billing-service/blob/main/…#L42"
    }
  ]
}
```

---

## 10. Search Strategy

### 10.1 Hybrid Search (RRF)

```java
// RetrievalService.java
public List<ChunkResult> retrieve(String query, SearchFilters filters, int topK) {
    float[] queryVector = embeddingService.embed(query);

    // Parallel execution using virtual threads (Java 21+)
    var semanticFuture = CompletableFuture.supplyAsync(
        () -> vectorRepo.findTopK(queryVector, filters, 20));
    var keywordFuture  = CompletableFuture.supplyAsync(
        () -> ftsRepo.search(query, filters, 20));

    var semantic = semanticFuture.join();
    var keyword  = keywordFuture.join();

    // Reciprocal Rank Fusion
    Map<UUID, Double> scores = new LinkedHashMap<>();
    IntStream.range(0, semantic.size()).forEach(i ->
        scores.merge(semantic.get(i).id(), 1.0 / (60 + i + 1), Double::sum));
    IntStream.range(0, keyword.size()).forEach(i ->
        scores.merge(keyword.get(i).id(), 1.0 / (60 + i + 1), Double::sum));

    var merged = scores.entrySet().stream()
        .sorted(Map.Entry.<UUID, Double>comparingByValue().reversed())
        .limit(40)
        .map(e -> chunkById.get(e.getKey()))
        .toList();

    return rerankingService.rerank(query, merged, topK); // Cohere
}
```

### 10.2 Metadata Filters

```json
{
  "query": "payment settlement",
  "filters": {
    "repository": "payment-service",
    "language":   "java",
    "fileType":   "source",
    "dateAfter":  "2024-01-01",
    "tags":       ["kafka", "settlement"]
  }
}
```

---

## 11. API Design

### Chat

```
POST /api/v1/chat                     SSE stream — send message, receive tokens
GET  /api/v1/conversations            list user's conversations
GET  /api/v1/conversations/{id}       get conversation with messages
DELETE /api/v1/conversations/{id}     delete conversation
POST /api/v1/messages/{id}/feedback   submit rating + comment
```

### Search

```
GET /api/v1/search?q=…&repo=…&language=…&page=0&size=10
```

### AI Feature APIs

```
POST /api/v1/ai/explain-api           explain an API endpoint
POST /api/v1/ai/generate-client       generate typed client (Java/Python/TS)
POST /api/v1/ai/generate-postman      export Postman collection
POST /api/v1/ai/generate-tests        generate unit tests for a class
POST /api/v1/ai/explain-error         explain stack trace + suggest fix
POST /api/v1/ai/summarize-repo        summarize a repository
POST /api/v1/ai/sequence-diagram      generate Mermaid sequence diagram
POST /api/v1/ai/compare-apis          diff two API versions
POST /api/v1/ai/review-pr             review pull request diff
```

### Admin (ADMIN role only)

```
POST   /api/v1/admin/sources              register new source
GET    /api/v1/admin/sources              list sources
POST   /api/v1/admin/sources/{id}/sync   trigger ingestion (publishes Kafka event)
GET    /api/v1/admin/sources/{id}/status/stream   SSE ingestion progress
DELETE /api/v1/admin/sources/{id}         remove source + all chunks
GET    /api/v1/admin/users               list users
PATCH  /api/v1/admin/users/{id}/role     change user role
GET    /api/v1/admin/prompts             list prompt templates
PUT    /api/v1/admin/prompts/{name}      update prompt template
```

---

## 12. Authentication & Authorization

### Auth Flow

```
1. User clicks "Login with Google / GitHub"
2. OAuth2 redirect to provider
3. Spring Security exchanges code → access token → user profile
4. App creates/updates User record (upsert by email)
5. App issues RS256-signed JWT (24h TTL)
6. Client stores JWT in memory (not localStorage)
7. All requests carry Authorization: Bearer <token>
8. JwtAuthFilter validates signature + expiry on every request
```

### RBAC

| Role | Permissions |
|---|---|
| `ADMIN` | All endpoints + manage sources, users, prompt templates |
| `DEVELOPER` | Chat, search, all AI feature APIs, feedback |
| `READ_ONLY` | Search only |

```java
@Bean
public SecurityWebFilterChain securityFilterChain(ServerHttpSecurity http) {
    return http
        .csrf(ServerHttpSecurity.CsrfSpec::disable)
        .authorizeExchange(auth -> auth
            .pathMatchers("/api/v1/admin/**").hasRole("ADMIN")
            .pathMatchers("/api/v1/chat/**", "/api/v1/ai/**").hasAnyRole("ADMIN","DEVELOPER")
            .pathMatchers("/api/v1/search/**").authenticated()
            .anyExchange().authenticated()
        )
        .oauth2Login(Customizer.withDefaults())
        .addFilterAt(jwtAuthFilter, SecurityWebFiltersOrder.AUTHENTICATION)
        .build();
}
```

---

## 13. Frontend Architecture

### Structure

```
eka-frontend/
├── index.html
├── vite.config.ts
├── package.json
└── src/
    ├── main.tsx
    ├── App.tsx
    ├── app/
    │   ├── router.tsx               React Router v6 routes
    │   └── providers.tsx            MantineProvider, QueryClientProvider, AuthProvider
    ├── features/
    │   ├── chat/
    │   │   ├── ChatPage.tsx
    │   │   ├── MessageList.tsx
    │   │   ├── MessageBubble.tsx    renders markdown + code blocks (Monaco)
    │   │   ├── CitationCard.tsx     expandable source chip
    │   │   ├── ChatInput.tsx
    │   │   └── hooks/
    │   │       └── useChatStream.ts SSE streaming hook
    │   ├── search/
    │   │   ├── SearchPage.tsx       faceted results with filter chips
    │   │   ├── SearchBar.tsx
    │   │   └── ResultCard.tsx       highlighted snippet
    │   ├── admin/
    │   │   ├── SourcesPage.tsx
    │   │   ├── AddSourceModal.tsx
    │   │   ├── IngestionStatus.tsx  live SSE progress bar per source
    │   │   ├── UsersPage.tsx
    │   │   └── PromptsPage.tsx
    │   └── auth/
    │       ├── LoginPage.tsx
    │       └── hooks/useAuth.ts
    ├── shared/
    │   ├── api/
    │   │   ├── chatApi.ts           TanStack Query hooks for chat endpoints
    │   │   ├── searchApi.ts
    │   │   └── adminApi.ts
    │   ├── components/
    │   │   ├── CodeBlock.tsx        Monaco read-only viewer
    │   │   └── MermaidDiagram.tsx   render Mermaid from LLM output
    │   └── utils/
    │       └── sseParser.ts         parse EventSource frames
    └── types/
        └── index.ts                 shared TypeScript interfaces
```

### Chat SSE Hook

```typescript
export function useChatStream() {
  const [messages, setMessages] = useState<Message[]>([]);
  const [streaming, setStreaming] = useState(false);

  const send = useCallback(async (text: string, conversationId?: string) => {
    setStreaming(true);
    const res = await fetch('/api/v1/chat', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream' },
      body: JSON.stringify({ message: text, conversationId }),
    });

    const reader  = res.body!.getReader();
    const decoder = new TextDecoder();
    let content   = '';

    while (true) {
      const { done, value } = await reader.read();
      if (done) break;
      for (const event of parseSse(decoder.decode(value))) {
        if (event.type === 'token') {
          content += event.data;
          setMessages(prev => updateLastAssistant(prev, content));
        } else if (event.type === 'citations') {
          setMessages(prev => attachCitations(prev, JSON.parse(event.data)));
        }
      }
    }
    setStreaming(false);
  }, []);

  return { messages, streaming, send };
}
```

---

## 14. Caching Strategy

| Cache | Key | TTL | Invalidation |
|---|---|---|---|
| Embedding | `embedding:{sha256}` | 7 days | Never (content-addressed) |
| Search results | `search:{sha256(query+filters)}` | 10 min | On new ingestion for affected source |
| Semantic search | `search:semantic:{embedding_hash}` | 10 min | Cosine similarity threshold (0.95) |
| Chat history | `chat:{conversationId}:history` | 1 hour | DB fallback on miss |
| Chat response | `chat:{sha256(system+prompt)}` | 30 sec | Eviction |
| Prompt template | `template:{name}` | 1 hour | On admin update |
| Rate limit bucket | `ratelimit:{userId}:{sha256(path)}` | 1 min | Auto-expire |

Rate limit defaults: 30 req/min for `/chat`, 60 req/min for `/search`.

---

## 15. Observability & Monitoring

### Metrics — Micrometer → Prometheus → Grafana

```java
// Key custom meters in eka-chat and eka-retrieval
Counter.builder("eka.chat.requests").tag("intent", intent.name()).register(registry);
Timer.builder("eka.llm.latency").tag("provider", provider).register(registry);
Timer.builder("eka.retrieval.latency").tag("type", "hybrid").register(registry);
Gauge.builder("eka.embedding.cache.hit.ratio", stats, Stats::hitRate).register(registry);
Counter.builder("eka.ingestion.chunks.total").tag("source_type", type).register(registry);
```

Dashboard panels: request rate, LLM p50/p95/p99, embedding latency, vector search latency,
cache hit ratio, token usage per day, estimated cost per request, Kafka consumer lag, DLQ depth.

### Distributed Tracing — OpenTelemetry → Jaeger

All in-process calls produce spans automatically via Spring Boot Actuator tracing.
`traceId` is propagated via Kafka message headers for async spans.

```yaml
management.tracing.sampling.probability: 0.1   # 10% prod, 100% dev
otel.exporter.otlp.endpoint: http://jaeger:4318
```

### Structured Logging — ELK

Logback JSON encoder. Fields per log line:
`traceId, spanId, userId, conversationId, intent, tokensUsed, latencyMs, cacheHit, kafkaOffset`


---

## 16. Deployment

### 16.1 Docker Compose (Development)

5 containers total — backend is a single JAR.

```yaml
# infra/docker-compose.yml
version: "3.9"

services:

  postgres:
    image: pgvector/pgvector:pg16
    environment:
      POSTGRES_DB: eka
      POSTGRES_USER: eka
      POSTGRES_PASSWORD: secret
    ports: ["5432:5432"]
    volumes:
      - pgdata:/var/lib/postgresql/data
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U eka"]
      interval: 10s
      timeout: 5s
      retries: 5

  redis:
    image: redis:7-alpine
    command: redis-server --appendonly yes
    ports: ["6379:6379"]
    volumes:
      - redisdata:/data

  kafka:
    image: confluentinc/cp-kafka:7.6.0
    environment:
      KAFKA_NODE_ID: 1
      KAFKA_PROCESS_ROLES: broker,controller
      KAFKA_CONTROLLER_QUORUM_VOTERS: "1@kafka:9093"
      KAFKA_LISTENERS: PLAINTEXT://0.0.0.0:9092,CONTROLLER://0.0.0.0:9093
      KAFKA_ADVERTISED_LISTENERS: PLAINTEXT://kafka:9092
      KAFKA_LISTENER_SECURITY_PROTOCOL_MAP: PLAINTEXT:PLAINTEXT,CONTROLLER:PLAINTEXT
      KAFKA_OFFSETS_TOPIC_REPLICATION_FACTOR: 1
      KAFKA_AUTO_CREATE_TOPICS_ENABLE: "true"
      CLUSTER_ID: "eka-dev-cluster"
    ports: ["9092:9092"]
    volumes:
      - kafkadata:/var/lib/kafka/data

  backend:
    build:
      context: ../eka-backend
      dockerfile: Dockerfile
    ports: ["8080:8080"]
    depends_on:
      postgres: { condition: service_healthy }
      redis:    { condition: service_started }
      kafka:    { condition: service_started }
    environment:
      DB_HOST: postgres
      REDIS_HOST: redis
      KAFKA_BOOTSTRAP: kafka:9092
      OPENAI_API_KEY: ${OPENAI_API_KEY}
      ANTHROPIC_API_KEY: ${ANTHROPIC_API_KEY}
      GOOGLE_CLIENT_ID: ${GOOGLE_CLIENT_ID}
      GOOGLE_CLIENT_SECRET: ${GOOGLE_CLIENT_SECRET}
      GITHUB_CLIENT_ID: ${GITHUB_CLIENT_ID}
      GITHUB_CLIENT_SECRET: ${GITHUB_CLIENT_SECRET}
      JWT_PRIVATE_KEY: ${JWT_PRIVATE_KEY}
      JWT_PUBLIC_KEY: ${JWT_PUBLIC_KEY}

  frontend:
    build:
      context: ../eka-frontend
      dockerfile: Dockerfile
    ports: ["3000:80"]
    depends_on: [backend]

volumes:
  pgdata:
  redisdata:
  kafkadata:
```

### 16.2 Backend Dockerfile

```dockerfile
# eka-backend/Dockerfile
FROM eclipse-temurin:25-jdk-alpine AS builder
WORKDIR /app
COPY . .
RUN ./gradlew :eka-app:bootJar --no-daemon -q

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=builder /app/eka-app/build/libs/eka-backend.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
```

### 16.3 Frontend Dockerfile

```dockerfile
# eka-frontend/Dockerfile
FROM node:20-alpine AS builder
WORKDIR /app
COPY package*.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:alpine
COPY --from=builder /app/dist /usr/share/nginx/html
COPY nginx.conf /etc/nginx/conf.d/default.conf
EXPOSE 80
```

```nginx
# eka-frontend/nginx.conf
server {
  listen 80;
  root /usr/share/nginx/html;
  index index.html;

  # Proxy API and SSE to backend
  location /api/ {
    proxy_pass         http://backend:8080;
    proxy_http_version 1.1;
    proxy_set_header   Connection "";          # keep-alive for SSE
    proxy_buffering    off;                    # required for SSE streaming
    proxy_cache        off;
  }

  # SPA fallback
  location / {
    try_files $uri $uri/ /index.html;
  }
}
```

### 16.4 Observability Stack (Optional Compose Override)

```yaml
# infra/docker-compose.observability.yml
services:
  prometheus:
    image: prom/prometheus:v2.51.0
    volumes:
      - ./prometheus.yml:/etc/prometheus/prometheus.yml
    ports: ["9090:9090"]

  grafana:
    image: grafana/grafana:10.4.0
    ports: ["3001:3000"]
    depends_on: [prometheus]

  jaeger:
    image: jaegertracing/all-in-one:1.56
    ports:
      - "16686:16686"  # Jaeger UI
      - "4318:4318"    # OTLP HTTP receiver

  elasticsearch:
    image: elasticsearch:8.13.0
    environment:
      discovery.type: single-node
      xpack.security.enabled: "false"
    ports: ["9200:9200"]

  kibana:
    image: kibana:8.13.0
    ports: ["5601:5601"]
    depends_on: [elasticsearch]
```

Run with: `docker compose -f docker-compose.yml -f docker-compose.observability.yml up`

### 16.5 Kubernetes (Production)

```
eka-backend   Deployment  — 2 replicas min, HPA up to 10 (CPU 70%)
eka-frontend  Deployment  — 2 replicas (nginx, stateless)
postgres      StatefulSet — managed RDS / CloudSQL preferred in prod
redis         StatefulSet — managed ElastiCache preferred in prod
kafka         StatefulSet — managed MSK / Confluent Cloud preferred in prod
```

Each deployment has:
- Liveness probe: `GET /actuator/health/liveness`
- Readiness probe: `GET /actuator/health/readiness`
- ConfigMap for non-secret env vars
- ExternalSecret (External Secrets Operator) for API keys
- Ingress with TLS via cert-manager

### 16.6 GitHub Actions CI/CD

```yaml
# .github/workflows/ci.yml
on:
  push:
    branches: [main, develop]
  pull_request:

jobs:
  backend-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { java-version: '25', distribution: 'temurin' }
      - run: ./gradlew test --no-daemon

  frontend-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-node@v4
        with: { node-version: '20' }
      - run: npm ci && npm test -- --run
        working-directory: eka-frontend

  build-push:
    needs: [backend-test, frontend-test]
    if: github.ref == 'refs/heads/main'
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - name: Build & push backend
        run: |
          docker build -t ghcr.io/${{ github.repository }}/eka-backend:${{ github.sha }} ./eka-backend
          docker push ghcr.io/${{ github.repository }}/eka-backend:${{ github.sha }}
      - name: Build & push frontend
        run: |
          docker build -t ghcr.io/${{ github.repository }}/eka-frontend:${{ github.sha }} ./eka-frontend
          docker push ghcr.io/${{ github.repository }}/eka-frontend:${{ github.sha }}

  deploy:
    needs: build-push
    runs-on: ubuntu-latest
    steps:
      - name: Helm deploy
        run: |
          helm upgrade --install eka ./infra/helm/eka \
            --set backend.image.tag=${{ github.sha }} \
            --set frontend.image.tag=${{ github.sha }}
```

---

## 17. Phase-wise Implementation Plan

### Phase 1 — Foundation (Weeks 1–4)

Goal: working chat over a single document source, everything wired end-to-end.

- [ ] Gradle multi-module project scaffold (all 8 modules, settings + root build files)
- [ ] Flyway migrations: users, sources, documents, document_chunks (pgvector), conversations, messages
- [ ] `eka-auth`: JWT (RS256) + Google OAuth2 login
- [ ] `eka-embedding`: OpenAI text-embedding-3-large + Redis cache
- [ ] `eka-ingestion`: Kafka consumer + Markdown + PDF connectors
- [ ] `eka-retrieval`: semantic-only search (pgvector) — keyword in Phase 2
- [ ] `eka-chat`: intent detection (rule-based) + basic RAG loop + SSE streaming (Claude)
- [ ] `eka-web`: `/chat`, `/search`, `/admin/sources` endpoints
- [ ] React frontend: login page, chat UI with SSE rendering, citations
- [ ] Docker Compose: backend + frontend + postgres + redis + kafka
- [ ] Admin UI: add source, trigger sync, live SSE progress bar

**Milestone:** Upload a PDF, ask a question, receive a grounded answer with citations.

---

### Phase 2 — Code & API Intelligence (Weeks 5–8)

Goal: GitHub and Swagger ingestion; code-aware answers with hybrid search.

- [ ] GitHub + Swagger / OpenAPI connectors
- [ ] `CodeAwareSplitter` for Java, TypeScript, Python
- [ ] `EndpointSplitter` for OpenAPI operations
- [ ] PostgreSQL FTS keyword search + RRF merge in `eka-retrieval`
- [ ] LLM-based intent fallback (for ambiguous queries)
- [ ] Conversation history persistence + Redis cache (last 20 turns)
- [ ] GitHub Actions CI pipeline (test + build on every PR)
- [ ] Feedback endpoint + star-rating UI component

**Milestone:** "Where is invoice created?" → file + class + Swagger endpoint link.

---

### Phase 3 — Advanced Features (Weeks 9–12)

Goal: Architecture Q&A, log analysis, all AI feature APIs.

- [ ] Confluence + Jira connectors
- [ ] Cohere reranking in `eka-retrieval`
- [ ] `QueryRewriter` (HyDE + step-back prompting)
- [ ] Architecture Q&A with Mermaid diagram generation
- [ ] Log / stack trace analysis endpoint
- [ ] `generate-tests`, `generate-client`, `review-pr`, `compare-apis` endpoints
- [ ] Prompt template management: DB-backed, admin UI editor, versioning
- [ ] `ContextBuilder` token budget enforcement + conversation summarisation
- [ ] DLQ consumer: persist failed jobs to `failed_jobs` table + admin retry UI

**Milestone:** Full AI feature API coverage; architecture diagrams rendered in UI.

---

### Phase 4 — Production Hardening (Weeks 13–16)

Goal: production-ready reliability, security, cost control.

- [ ] Rate limiting per user per endpoint (Redis token bucket)
- [ ] Search result caching (Redis, 10-min TTL, invalidation on sync)
- [ ] Token usage tracking + cost-per-request calculation
- [ ] Micrometer custom meters + Grafana dashboards
- [ ] OpenTelemetry traces + Kafka header propagation → Jaeger
- [ ] ELK structured JSON logging
- [ ] Kubernetes Helm chart + HPA for backend
- [ ] OWASP dependency check in CI
- [ ] GitHub Actions deploy workflow (build → push → helm upgrade)
- [ ] GitLab connector

**Milestone:** Production deployment with full observability; zero-downtime deploys.

---

### Phase 5 — Intelligence Upgrades (Weeks 17–20)

Goal: higher answer quality, multi-LLM routing, feedback loop.

- [ ] Multi-LLM routing: cheapest model for simple queries, best model for complex ones
- [ ] Fine-tune reranker based on feedback data (positive/negative signal)
- [ ] User feedback dashboard (rating trends per intent, per source)
- [ ] Web URL ingestion (JSoup crawler with robots.txt respect)
- [ ] React Flow: interactive architecture diagram explorer
- [ ] Monaco Editor: inline code explanation on hover
- [ ] Voyage AI embedding option (higher retrieval quality than OpenAI)
- [ ] Ollama support for fully air-gapped deployment
- [ ] Multi-tenant source visibility (per-team scoping)

---

## 18. Directory Structure

```
engineering-knowledge-assistant/
│
├── eka-backend/                          Spring Boot multi-module (Gradle, Groovy DSL)
│   ├── settings.gradle                  module includes
│   ├── build.gradle                     root build + dependency management
│   ├── gradlew / gradlew.bat
│   │
│   ├── eka-app/                         entry point — produces the fat JAR
│   │   ├── build.gradle
│   │   └── src/main/
│   │       ├── java/com/eka/EkaApplication.java
│   │       └── resources/
│   │           ├── application.yml
│   │           ├── application-dev.yml
│   │           └── db/migration/
│   │               ├── V1__initial_schema.sql
│   │               ├── V2__prompt_templates.sql
│   │               └── V3__failed_jobs.sql
│   │
│   ├── eka-common/                      domain models, DTOs, ports, enums
│   │   ├── build.gradle
│   │   └── src/main/java/com/eka/common/
│   │       ├── model/
│   │       ├── dto/
│   │       ├── port/
│   │       ├── enums/
│   │       └── config/
│   │
│   ├── eka-auth/                        JWT, OAuth2, Spring Security
│   │   ├── build.gradle
│   │   └── src/main/java/com/eka/auth/
│   │
│   ├── eka-embedding/                   embedding model + Redis cache
│   │   ├── build.gradle
│   │   └── src/main/java/com/eka/embedding/
│   │
│   ├── eka-retrieval/                   hybrid search, RRF, reranking
│   │   ├── build.gradle
│   │   └── src/main/java/com/eka/retrieval/
│   │
│   ├── eka-chat/                        RAG orchestration, LLM streaming
│   │   ├── build.gradle
│   │   └── src/main/java/com/eka/chat/
│   │
│   ├── eka-graph/                       Knowledge graph (Neo4j)
│   │   ├── build.gradle
│   │   └── src/main/java/com/eka/graph/
│   │       ├── domain/
│   │       │   ├── model/GraphNode.java
│   │       │   └── port/GraphRepository.java
│   │       ├── application/service/EntityExtractor.java
│   │       └── infrastructure/GraphAdapter.java
│   │
│   ├── eka-ingestion/                   Kafka consumer, connectors, pipeline
│   │   ├── build.gradle
│   │   └── src/main/java/com/eka/ingestion/
│   │       ├── api/
│   │       ├── pipeline/
│   │       ├── connector/
│   │       └── dlq/
│   │
│   └── eka-web/                         REST controllers, SSE endpoints
│       ├── build.gradle
│       └── src/main/java/com/eka/web/
│           ├── chat/
│           ├── search/
│           ├── ai/
│           ├── admin/
│           ├── feedback/
│           └── advice/
│
├── eka-frontend/                         React + Vite single app
│   ├── package.json
│   ├── vite.config.ts
│   ├── tsconfig.json
│   ├── nginx.conf
│   ├── Dockerfile
│   └── src/
│       ├── main.tsx
│       ├── App.tsx
│       ├── app/
│       ├── features/
│       │   ├── chat/
│       │   ├── search/
│       │   ├── admin/
│       │   └── auth/
│       ├── shared/
│       │   ├── api/
│       │   ├── components/
│       │   └── utils/
│       └── types/
│
└── infra/
    ├── docker-compose.yml
    ├── docker-compose.observability.yml
    ├── prometheus.yml
    └── helm/
        └── eka/
            ├── Chart.yaml
            ├── values.yaml
            └── templates/
                ├── backend-deployment.yaml
                ├── frontend-deployment.yaml
                ├── backend-hpa.yaml
                └── ingress.yaml
```

---

## Key Design Decisions

| Decision | Choice | Reason |
|---|---|---|
| Backend topology | Single Spring Boot app, Gradle multi-module | No network overhead; module boundaries preserved; easy extraction later |
| Build tool | Gradle (Groovy DSL) | Faster incremental builds, cleaner multi-module syntax vs Maven, widely familiar |
| Messaging | Kafka from Phase 1 | Ingestion is long-running and failure-prone; async + DLQ from day one |
| Vector DB | PostgreSQL + pgvector | No extra infra; metadata filtering; SQL joins; good enough for internal scale |
| LLM abstraction | Spring AI | Provider-agnostic; swap Claude ↔ GPT ↔ Ollama via config |
| Streaming | SSE over WebSocket | Server-push only; HTTP/2 compatible; stateless; no WS upgrade needed |
| Hybrid search | Semantic + FTS + RRF + Cohere rerank | Vector alone misses exact matches; keyword alone misses semantics |
| Embedding cache | Redis SHA-256 keyed | Re-syncs skip unchanged chunks; >80% cache hit rate target |
| Auth | RS256 JWT + OAuth2 | Stateless across modules; social login UX; no session affinity needed |
| Frontend state | TanStack Query | Separates server state from UI state; background refetch; deduplication |

---

*Document version: 2.0 — July 2026*
