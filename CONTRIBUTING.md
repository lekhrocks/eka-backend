# Contributing

Thanks for your interest in EKA.

## Quick Start

```bash
git clone <repo-url>
cd eka-backend
docker compose up -d
./gradlew :eka-app:bootRun --args='--spring.profiles.active=dev'
```

See [README.md](./README.md) for detailed setup.

## Development Workflow

1. **Pick an issue** — comment to claim it.
2. **Branch from `main`** — `git checkout -b feat/your-feature` or `fix/your-bug`.
3. **Make changes** — keep modules focused; each subproject has a single responsibility.
4. **Run tests** — `./gradlew :eka-test:test` (unit) and `./gradlew :eka-test:integrationTest` (Docker required).
5. **Build locally** — `./gradlew build` before pushing (runs OWASP check + coverage gate).
6. **Open a PR** — link the issue, describe the change, add test coverage.

## Coding Conventions

- **Java 21** — use records, sealed classes, pattern matching, text blocks where appropriate.
- **Virtual threads** preferred over blocking I/O pools — most external calls (DB, Kafka, HTTP) already route through Spring WebFlux or virtual-thread-enabled clients.
- **Reactive chains** where the call path is I/O-bound (Kafka consumers, HTTP connectors, streaming endpoints). Keep domain logic synchronous unless composition requires it.
- **Hexagonal architecture** — domain ports in `eka-common`, adapters in the owning module. Controllers never access repositories directly.
- **No circular dependencies** between modules. `eka-app` wires everything.
- **Formatting** — standard IntelliJ defaults (4-space indent, no tabs). A `.editorconfig` is at the root.

## Tests

- **Unit tests** in each submodule under `src/test/` — JUnit 5, Mockito.
- **Integration tests** in `eka-test` — Testcontainers (PostgreSQL, Redis, Kafka), WireMock for external APIs.
- **Coverage gate** — JaCoCo enforces ≥30% line coverage across the aggregate report.
- **No real API keys in tests** — LLM and embedding calls use mock providers (`MockLlmAdapter`, `MockEmbeddingAdapter`). OAuth2 flows use programmatically-generated JWT keys.

## Adding a New Connector

1. Add a connector implementation in `eka-ingestion/src/main/java/com/eka/ingestion/connector/`.
2. Implement the `Connector` port from `eka-common`.
3. Register in `ConnectorRegistry` (or use `@Component` if auto-detection fits).
4. Add WireMock-based integration tests in `eka-test`.
5. Document the connector in `docs/04-ingestion-pipeline.md`.

## PR Checklist

- [ ] Code compiles without warnings
- [ ] `./gradlew build` passes (tests + OWASP + coverage)
- [ ] New code has unit tests (≥80% for the changed paths)
- [ ] Integration tests updated if touching external integrations
- [ ] `IMPLEMENTATION.md` or `docs/` updated for architectural changes
- [ ] No secrets, personal data, or hardcoded credentials committed

## Code of Conduct

Be respectful, constructive, and assume good faith. This is a small project — every contribution matters.

## Questions?

Open a discussion or reach out via the issue tracker.
