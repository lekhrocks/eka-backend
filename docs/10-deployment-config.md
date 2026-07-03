# EKA Backend — Deployment & Configuration

---

## Build & Deployment

### Docker Build

```mermaid
flowchart LR
    subgraph "Multi-stage Docker Build"
        Builder[Stage 1: eclipse-temurin:25-jdk-alpine]
        Runtime[Stage 2: eclipse-temurin:25-jre-alpine]
    end

    Source[Source Code] --> Builder
    Builder --> |"./gradlew :eka-app:bootJar"| JAR[eka-backend.jar]
    JAR --> Runtime
    Runtime --> Image[Docker Image<br/>EXPOSE 8080]
```

### Gradle Build

```bash
# Build everything
./gradlew build

# Build bootable JAR only
./gradlew :eka-app:bootJar

# Run tests only (excludes integration)
./gradlew :eka-test:test

# Run integration tests (requires Docker)
./gradlew :eka-test:integrationTest

# Security vulnerability check (CVSS >= 7 fails build)
./gradlew dependencyCheckAnalyze
```

---

## Configuration Properties

| Prefix                       | Key                     | Default                                  | Description               |
|------------------------------|-------------------------|------------------------------------------|---------------------------|
| `spring.datasource`          | `url`                   | `jdbc:postgresql://localhost:5432/eka`   | PostgreSQL connection     |
| `spring.datasource`          | `username`              | postgres-e                               | DB user                   |
| `spring.datasource`          | `password`              | postgres                                 | DB password               |
| `spring.jpa`                 | `hibernate.ddl-auto`    | validate                                 | Schema validation         |
| `spring.flyway`              | `enabled`               | true                                     | Migration enabled         |
| `spring.data.redis`          | `host`                  | localhost                                | Redis host                |
| `spring.data.redis`          | `port`                  | 6379                                     | Redis port                |
| `spring.kafka`               | `bootstrap-servers`     | localhost:9092                           | Kafka broker              |
| `spring.kafka.consumer`      | `group-id`              | eka-ingestion                            | Consumer group            |
| `eka.rate-limiting`          | `enabled`               | true                                     | Rate limiting on/off      |
| `eka.rate-limiting`          | `default-limit`         | 100                                      | Max requests per window   |
| `eka.rate-limiting`          | `window-seconds`        | 60                                       | Window duration           |
| `eka.jwt`                    | `ttl-hours`             | 24                                       | JWT validity              |
| `eka.llm.routing`            | `default-provider`      | anthropic                                | Default LLM provider      |
| `eka.llm.routing`            | `overrides`             | `{DOCUMENT_QA: openai, GENERAL: openai}` | Per-intent provider       |
| `eka.llm.active-provider`    | -                       | anthropic                                | Active provider           |
| `eka.embedding`              | `provider`              | openai                                   | Embedding provider        |
| `eka.context`                | `token-budget`          | 12000                                    | Context token limit       |
| `eka.context`                | `summarize-after-turns` | 10                                       | History summary threshold |
| `eka.kafka.topics`           | `ingestion-requests`    | eka.ingestion.requests                   | Requests topic            |
| `eka.kafka.topics`           | `ingestion-status`      | eka.ingestion.status                     | Status topic              |
| `eka.kafka.topics`           | `ingestion-dlq`         | eka.ingestion.dlq                        | Dead letter queue         |
| `spring.ai.openai`           | `api-key`               | -                                        | OpenAI API key            |
| `spring.ai.openai.embedding` | `model`                 | text-embedding-3-large                   | Embedding model           |
| `spring.ai.anthropic`        | `api-key`               | -                                        | Anthropic API key         |
| `spring.ai.anthropic.chat`   | `model`                 | claude-3-5-sonnet-20241022               | Chat model                |
| `spring.ai.anthropic.chat`   | `options.max-tokens`    | 4096                                     | Max response tokens       |
| `spring.ai.ollama`           | `base-url`              | http://localhost:11434                   | Ollama endpoint           |
| `management.tracing`         | `sampling.probability`  | 0.1                                      | Trace sampling rate       |
| `otel`                       | `traces.exporter`       | otlp                                     | Trace exporter            |

### Environment Variables

| Variable            | Maps To                       | Description           |
|---------------------|-------------------------------|-----------------------|
| `DB_HOST`           | `spring.datasource.url`       | Database hostname     |
| `JWT_PRIVATE_KEY`   | `eka.jwt.private-key`         | RSA private key (PEM) |
| `JWT_PUBLIC_KEY`    | `eka.jwt.public-key`          | RSA public key (PEM)  |
| `OPENAI_API_KEY`    | `spring.ai.openai.api-key`    | OpenAI API key        |
| `ANTHROPIC_API_KEY` | `spring.ai.anthropic.api-key` | Anthropic API key     |

---

## Infrastructure Dependencies

```mermaid
flowchart TB
    App[eka-backend.jar] --> PG[(PostgreSQL 16 + pgvector)]
    App --> Redis[(Redis 7)]
    App --> Kafka[Kafka Broker]
    App --> Jaeger[Jaeger / OTEL Collector]
    App --> Cohere[Cohere API]
    App --> OpenAI[OpenAI API]
    App --> Anthropic[Anthropic API]

    subgraph "External Knowledge Sources"
        GH[GitHub API]
        GL[GitLab API]
        CF[Confluence API]
        JR[Jira API]
    end

    App --> GH
    App --> GL
    App --> CF
    App --> JR
```

## Profiles

| Profile   | Config                            | Purpose                                                                                    |
|-----------|-----------------------------------|--------------------------------------------------------------------------------------------|
| `default` | `application.yml`                 | Production defaults                                                                        |
| `dev`     | `application-dev.yml`             | SQL logging, debug logs, 100% tracing, rate limiting disabled, reduced token budget (4000) |
| `test`    | (inline in `BaseIntegrationTest`) | Testcontainers, mock JWT keys                                                              |

---

## Monitoring

### Actuator Endpoints

| Path                   | Enabled    |
|------------------------|------------|
| `/actuator/health`     | ✅ Public   |
| `/actuator/info`       | ✅ Public   |
| `/actuator/prometheus` | ✅ Internal |
| `/actuator/metrics`    | ✅ Internal |

### Structured Logging (Logstash)

Production logging outputs JSON via LogstashEncoder:

```json
{
  "@timestamp": "...",
  "level": "INFO",
  "traceId": "...",
  "spanId": "...",
  "userId": "...",
  "conversationId": "...",
  "intent": "...",
  "tokensUsed": 150,
  "latencyMs": 2340,
  "cacheHit": true,
  "kafkaOffset": 42
}
```

### Micrometer Metrics

Key metrics recorded:

- `eka.chat.tokens` — Counter for tokens used
- `eka.chat.request.duration` — Timer for request latency
- `eka.search.requests` — Counter for search requests
- `eka.cache.hits` — Counter for cache hits
- `eka.cache.misses` — Counter for cache misses

### Distributed Tracing

OpenTelemetry with W3C trace context propagation via Kafka headers:

- Trace endpoint: `http://localhost:4318/v1/traces`
- Propagators: `tracecontext, baggage`
- Sampling: 10% (production), 100% (dev)
