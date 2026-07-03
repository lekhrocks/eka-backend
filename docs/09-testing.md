# EKA Test Module — Testing Strategy

**Module:** `eka-test`  
**Package:** `com.eka.test`  
**Framework:** JUnit 5, Testcontainers, WireMock, Reactor Test

---

## Test Architecture

```mermaid
flowchart TB
    subgraph "eka-test"
        subgraph "Support"
            TA[TestApplication]
            BIT[BaseIntegrationTest]
            TJI[TestJwtKeyInitializer]
            TBC[TestBeansConfig]
            MEA[MockEmbeddingAdapter]
            MLA[MockLlmAdapter]
        end
        
        subgraph "Integration Tests"
            AIT[ApplicationIntegrationTest]
        end
        
        subgraph "Unit Tests"
            JWT[JwtServiceTest]
            RLF[RateLimitingFilterTest]
            IDT[IntentDetectorTest]
            AFT[AiFeatureServiceTest]
            CBT[ContextBuilderTest]
            CCT[ConversationCacheServiceTest]
            LRT[LlmRouterTest]
            PBT[PromptBuilderTest]
            QRT[QueryRewriterTest]
            EST[EmbeddingServiceTest]
            CST[ChunkingServiceTest]
            CFT[ConnectorFactoryTest]
            MCT[MarkdownConnectorTest]
            RST[RetrievalServiceTest]
        end
    end

    subgraph "Test Infrastructure"
        PG[(Testcontainers<br/>PostgreSQL 16 + pgvector)]
        Kafka[(Testcontainers<br/>Kafka 7.6.0)]
        Redis[(Testcontainers<br/>Redis 7 Alpine)]
    end

    BIT --> PG
    BIT --> Kafka
    BIT --> Redis
    BIT --> TJI
    BIT --> TBC
```

---

## Test Infrastructure

### BaseIntegrationTest (`BaseIntegrationTest.java`)

Abstract base class providing:

- `@SpringBootTest(classes=TestApplication, webEnvironment=RANDOM_PORT)`
- `@Testcontainers` for PostgreSQL 16 + pgvector, Kafka 7.6.0, Redis 7
- `@Transactional` + `@Rollback` for test isolation
- `@ActiveProfiles("test")`

### TestApplication (`TestApplication.java`)

Custom Spring Boot application:

```java
@SpringBootApplication(scanBasePackages = "com.eka")
@EntityScan("com.eka.common.domain.model")
```

Scans all modules and registers JPA entities from the common module.

### TestJwtKeyInitializer (`TestJwtKeyInitializer.java`)

`ApplicationContextInitializer` that generates RSA-2048 keypair at startup and injects PEM-encoded keys into Spring
Environment as `TEST_JWT_PRIVATE_KEY` / `TEST_JWT_PUBLIC_KEY`.

### Mock Providers

| Mock                     | Implements      | Behavior                                                          |
|--------------------------|-----------------|-------------------------------------------------------------------|
| **MockEmbeddingAdapter** | `EmbeddingPort` | Deterministic 1536-dim vectors via hashCode + Fibonacci hash      |
| **MockLlmAdapter**       | `LlmPort`       | Streams 4 tokens including provider name + truncated user message |

---

## Unit Test Breakdown

### Auth Tests

| Test                   | File                                    | What It Tests                                                                  |
|------------------------|-----------------------------------------|--------------------------------------------------------------------------------|
| JwtServiceTest         | `unit/auth/JwtServiceTest.java`         | Sign + validate tokens; rejects invalid/expired tokens (0-second expiry)       |
| RateLimitingFilterTest | `unit/auth/RateLimitingFilterTest.java` | Allows under limit, blocks over limit (429 + Retry-After), skips non-API paths |

### Chat Tests

| Test                         | File                                          | What It Tests                                                                                                             |
|------------------------------|-----------------------------------------------|---------------------------------------------------------------------------------------------------------------------------|
| AiFeatureServiceTest         | `unit/chat/AiFeatureServiceTest.java`         | Architecture, log analysis, test generation, PR review, API comparison, diagram, summarization with mock LlmPort          |
| ContextBuilderTest           | `unit/chat/ContextBuilderTest.java`           | Builds context with chunks (with/without fileSources), empty chunks, long history triggering summarization (>20 messages) |
| ConversationCacheServiceTest | `unit/chat/ConversationCacheServiceTest.java` | Cache hit returns from Redis, cache miss loads from DB, empty for unknown conversation, add message to Redis              |
| LlmRouterTest                | `unit/chat/LlmRouterTest.java`                | Routes LOG_ANALYSIS → default, CODE_QUERY by override → anthropic, short GENERAL → openai, long GENERAL → default         |
| PromptBuilderTest            | `unit/chat/PromptBuilderTest.java`            | Returns default for unknown intent, CODE_QUERY prompt contains "software engineer", uses DB template when available       |
| QueryRewriterTest            | `unit/chat/QueryRewriterTest.java`            | Rewrites query with HyDE, returns non-empty for short query                                                               |

### Common Tests

| Test               | File                                  | What It Tests                                                                                                  |
|--------------------|---------------------------------------|----------------------------------------------------------------------------------------------------------------|
| IntentDetectorTest | `unit/common/IntentDetectorTest.java` | Detects CODE_QUERY, API_QUERY, LOG_ANALYSIS, ARCHITECTURE_QUERY, DOCUMENT_QA via keywords; defaults to GENERAL |

### Embedding Tests

| Test                 | File                                       | What It Tests                                                            |
|----------------------|--------------------------------------------|--------------------------------------------------------------------------|
| EmbeddingServiceTest | `unit/embedding/EmbeddingServiceTest.java` | Returns cached embedding, calls API on cache miss, caches after API call |

### Ingestion Tests

| Test                  | File                                        | What It Tests                                                                                                                |
|-----------------------|---------------------------------------------|------------------------------------------------------------------------------------------------------------------------------|
| ChunkingServiceTest   | `unit/ingestion/ChunkingServiceTest.java`   | Short text = 1 chunk, long text = multiple chunks, code-aware splits Java/Python, splits Java methods by function boundaries |
| ConnectorFactoryTest  | `unit/ingestion/ConnectorFactoryTest.java`  | Resolves MarkdownConnector, throws for unknown type, resolves correctly with multiple connectors                             |
| MarkdownConnectorTest | `unit/ingestion/MarkdownConnectorTest.java` | Reads from file, returns empty for missing file, null URL                                                                    |

### Retrieval Tests

| Test                 | File                                       | What It Tests                                                                                                             |
|----------------------|--------------------------------------------|---------------------------------------------------------------------------------------------------------------------------|
| RetrievalServiceTest | `unit/retrieval/RetrievalServiceTest.java` | Semantic search returns results (mocked), semantic returns empty on no match, hybrid merges vector + FTS through reranker |

---

## Test Configuration

The `build.gradle` for `eka-test`:

- Uses `spring-boot-starter-test`, `io.projectreactor:reactor-test`, `org.testcontainers:postgresql`,
  `org.testcontainers:kafka`, `org.testcontainers:testcontainers`, `org.wiremock:wiremock-standalone`,
  `io.jsonwebtoken:jjwt-api`/`impl`/`jackson`
- Separate `integrationTest` task (requires Docker, 10-min timeout, `shouldRunAfter test`)
- Unit test task excludes `com/eka/test/integration/**`
