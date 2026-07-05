# Engineering Knowledge Assistant (EKA)

AI-powered engineering assistant that understands APIs, codebases, architecture, documentation, and production systems.

## Architecture

Hexagonal (ports-and-adapters) multi-module Spring Boot backend:

```
eka-backend/
├── eka-common/     # Domain models, DTOs, enums, ports
├── eka-auth/       # OAuth2 authentication, JWT, rate limiting
├── eka-embedding/  # Embedding providers (OpenAI, Voyage) + Redis cache
├── eka-ingestion/  # Document ingestion pipeline via connectors + Kafka
├── eka-retrieval/  # Hybrid search (pgvector + FTS) + Cohere reranking
├── eka-chat/       # Chat service, LLM routing, intent detection, prompt templates
├── eka-graph/      # Knowledge graph (Neo4j) — entity extraction, graph traversal RAG
├── eka-web/        # REST controllers, exception handling, WebSocket
└── eka-app/        # Bootable application assembly
```

## Tech Stack

- **Language:** Java 25
- **Framework:** Spring Boot 3.5 (WebFlux)
- **Database:** PostgreSQL 16 + pgvector
- **Cache:** Redis 7
- **Messaging:** Apache Kafka
- **AI:** Spring AI — Anthropic, OpenAI, Ollama
- **Search:** pgvector (vector) + PostgreSQL FTS (keyword) + Cohere reranking
- **Auth:** OAuth2 (Google, GitHub) + JWT (RS256)
- **Observability:** Micrometer + OpenTelemetry + Jaeger, Prometheus
- **Build:** Gradle 9.x with OWASP dependency-check, JaCoCo coverage

## Quick Start

```bash
# Start infrastructure
cd eka-backend
docker compose up -d

# Build and run (dev profile — ephemeral JWT keys, no external API keys required)
./gradlew :eka-app:bootRun --args='--spring.profiles.active=dev'
```

The app starts on `http://localhost:8080` with mock LLM and embedding fallbacks. Set `OPENAI_API_KEY` and other env vars to enable real AI features.

## Profiles

| Profile | Use |
|---------|-----|
| `dev` | Development — debug logging, 100% tracing, no rate limiting |
| `local` | Local with disabled AI auto-configs, no Kafka consumers |

## CI/CD

- **CI:** GitHub Actions — `./gradlew test build dependencyCheckAnalyze` on PRs
- **CD:** Docker build + Helm deploy to Kubernetes on push to `main`

## License

MIT
