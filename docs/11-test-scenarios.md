# EKA Backend — Test Scenario Document

**Goal:** Achieve 75% line coverage across all modules with production code.

**Current:** 23.9% (749/3138 lines)  
**Target:** 75% (2353 lines) → **1604 more lines to cover**

---

## Strategy

Prioritize in this order:
1. **Small 0% classes** with simple logic (DTOs, configs, model entities) — easy wins
2. **Already-partially-covered classes** to get them to 100% (AiFeatureService, EmbeddingService, ChunkingService)
3. **Medium-complexity services** with clear behavior (ChatService, LlmAdapter, ConversationalService)
4. **Complex adapters** that benefit from more coverage (CohereRerankingAdapter, connectors)

---

## Module-by-Module Coverage Plan

### 1. eka-common — Shared Domain

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| All 11 DTOs (AiRequest, AiResponse, ChatRequest, ChatResponse, ChunkResult, Citation, SearchRequest, SearchResult, IngestionRequestEvent, IngestionStatusDto, IngestionStatusEvent) | 2-6 each | 0% | 🟢 Trivial | Assert construction, field access, defaults. Records are simple — one assert per field. |
| JacksonConfig | 14 | 0% | 🟢 Trivial | Assert ObjectMapper bean is created, has JavaTimeModule + VectorModule registered |
| VectorSerializer | 10 | 0% | 🟢 Trivial | Create ObjectMapper, serialize float[] array, verify JSON array output |
| All JPA entities (User, Source, Document, DocumentChunk, Conversation, Message, Feedback, PromptTemplate, FailedJob, SourceTeam) | 4-12 each | 0% | 🟢 Easy | Test builder/constructor, @PrePersist sets timestamps, default values for enums |
| LlmPort (interface) | 2 | 0% | 🟢 Trivial | Interface — not testable directly |

**Subtotal: ~120 lines, ~$0$ risks**

### 2. eka-auth — Authentication

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| JwtService | 74 | 89.2% | 🟢 Easy | Tests exist — add edge cases: missing claims, malformed token, expired token boundary |
| JwtAuthFilter | 30 | 0% | 🟡 Medium | Reactive WebFilter: test with valid JWT, expired JWT, missing header, malformed header |
| SecurityConfig | 36 | 0% | 🟡 Medium | Assert authorization rules per path: ADMIN only, DEVELOPER allowed, unauthenticated → 401 |
| OAuth2UserService | 19 | 0% | 🟡 Medium | Test loadUser with mock OidcUserRequest, verify UserService.findOrCreate called |
| UserService | 17 | 0% | 🟢 Easy | Test findOrCreate: user exists (returns existing), user doesn't exist (creates new) |
| RateLimitingFilter | 29 | 96.6% | 🟢 Easy | 1 line uncovered — check the edge case |
| RateLimitChecker | 1 | — | 🟢 Trivial | Interface — skip |

**Subtotal: ~100 lines**

### 3. eka-chat — Chat Engine

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| **AiFeatureService** | 78 | 64.1% | 🟢 Easy | Tests exist for 5 features. Add the remaining 5: explainApi, generatePostman, summarizeRepo, generateClient, compareApis |
| **ChatService** | 127 | 0% | 🔴 Hard | Large orchestrator with 11 deps. Test with mocked deps: verify intent detection triggered, retrieval called, context built, streaming returned, conversation persisted. Break into focused tests for each step. |
| CitationExtractor | 52 | 0% | 🟡 Medium | Test: extraction with [N] markers, without markers (fallback), duplicate markers, empty chunks, blank answer |
| ConversationService | 32 | 0% | 🟢 Easy | Test CRUD: createConversation, addMessage, getMessages, listByUserId, deleteConversation |
| ConversationCacheService | 64 | 84.4% | 🟢 Easy | ~10 uncovered — add tests for cache TTL refresh, max history trimming, deserialization errors |
| FeedbackCollector | 25 | 0% | 🟢 Easy | Test recordSignal with explicit rating, implicit click, empty chunk list |
| PromptTemplateService | 62 | 3.2% | 🟡 Medium | Test: getTemplate cache hit/miss, listAll, create, update (version bump + cache evict), deactivate (cache evict) |
| SearchCacheService | 38 | 0% | 🟢 Easy | Test: set/get with different query/mode/size, cache miss returns empty, cache hit returns data |
| LlmAdapter | 56 | 3.6% | 🟡 Medium | Test: stream with available provider, missing provider (fallback), provider selection |
| ContextBuilder | 85 | 95.3% | 🟢 Easy | ~4 uncovered lines — add edge: empty history, summarize boundary at exactly 20 messages |
| IntentDetector | 34 | 88.2% | 🟢 Easy | ~4 lines — add test for LOG_PATTERN detection |
| LlmRouter | 18 | 100% | 🟢 None | Already 100% |
| PromptBuilder | 15 | 100% | 🟢 None | Already 100% |
| QueryRewriter | 16 | 100% | 🟢 None | Already 100% |

**Subtotal: ~400 lines**

### 4. eka-embedding — Embeddings

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| EmbeddingService | 44 | 77.3% | 🟢 Easy | ~10 uncovered — test provider selection (voyage fallback), cache set failure non-fatal |
| EmbeddingCacheAdapter | 24 | 8.3% | 🟢 Easy | Test: get returns cached value, get returns empty for miss, set stores correctly |
| OpenAiEmbeddingAdapter | 2 | 0% | 🟢 Trivial | Implement interface, verify delegation to EmbeddingModel |
| VoyageEmbeddingAdapter | 54 | 0% | 🟡 Medium | Test with WireMock: successful response, API error, missing API key |

**Subtotal: ~80 lines**

### 5. eka-ingestion — Ingestion Pipeline

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| ChunkingService | 70 | 77.1% | 🟢 Easy | ~16 uncovered — add test for heading-aware splitter routing, null/empty content |
| CodeAwareSplitter | 126 | 58.7% | 🟡 Medium | Tests exist for Java/Python. Add TypeScript function patterns, fallback for unsupported language, max size enforcement > 2000 chars |
| HeadingAwareSplitter | 92 | 6.5% | 🟡 Medium | Test: ATX headings # through ####, section > 1600 chars (sliding window), no headings (single chunk) |
| MetadataEnricher | 18 | 0% | 🟢 Easy | Test: enrich copies documentId, filePath, language, repository, apiName to each chunk |
| ConnectorFactory | 18 | 100% | 🟢 None | Already 100% |
| MarkdownConnector | 64 | 78.1% | 🟢 Easy | ~14 uncovered — add test for URL fetch, null content edge case |
| PdfConnector | 46 | 13% | 🟡 Medium | Test with mock PDF via Tika, missing file returns empty, corrupt PDF handled gracefully |
| Other connectors (GitHub, GitLab, Confluence, Jira, Swagger, Web) | 80-170 each | 0% | 🔴 Hard | HTTP-heavy — use WireMock. Focus on 1-2 connectors (Confluence and Swagger are lighter). |
| Kafka configs (KafkaConfig, KafkaConsumerConfig) | 28, 10 | 0% | 🟢 Easy | Test topic beans created with correct partitions/replicas, error handler retry config |
| IngestionConsumer | 71 | 0% | 🔴 Hard | Complex orchestration. Test with mocked deps — verify chunking called, embedding called, status published |
| DlqConsumer | 28 | 0% | 🟢 Easy | Test consumer persists FailedJob record |
| IngestionPublisher | 18 | 0% | 🟢 Easy | Verify KafkaTemplate.send called with correct event |
| StatusPublisher | 16 | 0% | 🟢 Easy | Same pattern as IngestionPublisher |
| VectorStoreWriter | 54 | 0% | 🟡 Medium | Test upsert builds correct SQL, handles conflict on id |

**Subtotal: ~300 lines**

### 6. eka-retrieval — Search & Reranking

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| RetrievalService | 147 | 61.9% | 🟡 Medium | ~56 uncovered. Test: hybrid search with filters, empty results from both legs, reranker down (fallback), null filter values |
| MetadataFilterBuilder | 14 | 0% | 🟢 Easy | Test builder: all filters set, partial filters, empty, tags array SQL format |
| MetadataFilterBuilder.Builder | 40 | 0% | 🟢 Easy | Test each filter combination, isEmpty check, ILIKE pattern for fileType |
| CohereRerankingAdapter | 73 | 0% | 🟡 Medium | Test with WireMock: successful rerank response, API error (graceful fallback), empty candidates |
| FtsSearchRepository | ~10 | — | 🟢 N/A | Spring Data interface — covered by integration tests |
| VectorSearchRepository | ~10 | — | 🟢 N/A | Spring Data interface — covered by integration tests |

**Subtotal: ~130 lines**

### 7. eka-web — REST Controllers

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| All 10 AI controllers (Architecture, CompareApis, ExplainApi, GenerateClient, GeneratePostman, GenerateTests, LogAnalysis, ReviewPr, SequenceDiagram, SummarizeRepo) | 4-8 each | 0% | 🟢 Easy | Each is a one-method delegate. Test with WebTestClient: verify valid request returns 200, invalid request returns 400 |
| ChatController | 4 | 0% | 🟢 Easy | Test SSE stream returns Flux |
| ConversationController | 8 | 0% | 🟢 Easy | Test list, get, delete |
| SearchController | 52 | 0% | 🟡 Medium | Test: search with various params, cache hit returns cached result, metrics recorded |
| FeedbackController | 20 | 0% | 🟢 Easy | Test: submit feedback persists, triggers reranker signal |
| SourceController | 35 | 0% | 🟡 Medium | Test: create source, list, trigger sync, SSE stream |
| FailedJobController | 17 | 0% | 🟢 Easy | Test: list all, retry job |
| UserController | 13 | 0% | 🟢 Easy | Test: list users, update role |
| PromptTemplateController | 10 | 0% | 🟢 Easy | Test: CRUD |
| IngestionStatusConsumer | 22 | 0% | 🟡 Medium | Test Kafka event → Sinks.Many emission |
| IngestionStatusSinkConfig | 4 | 0% | 🟢 Easy | Test sink multicast config |
| GlobalExceptionHandler | 28 | 0% | 🟢 Easy | Test: validation error → 400, IllegalArgumentException → 400, generic Exception → 500 |
| ErrorResponse | 2 | 0% | 🟢 Trivial | Test construction |

**Subtotal: ~130 lines**

### 8. eka-app — Config

| Class | Lines | Current | Effort | Tests to Add |
|-------|-------|---------|--------|-------------|
| ChatConfig | 14 | 0% | 🟢 Easy | Test @ConfigurationProperties binding |
| RateLimitConfig | 16 | 0% | 🟡 Medium | Test rateLimitChecker bean creation with rate limiting enabled/disabled |
| EkaApplication | 6 | 0% | 🟢 Trivial | Context load test (covered by integration) |

**Subtotal: ~36 lines**

---

## Priority Order

### Phase 1 — Easy Wins (~400 lines)

1. All 11 DTOs in `eka-common/application/dto/` — 26 lines
2. All 10 JPA entities in `eka-common/domain/model/` — ~60 lines
3. All 4 enums in `eka-common/domain/enums/` (already 100%, verify) — 0 lines
4. `JacksonConfig` + `VectorSerializer` — 24 lines
5. `ChatConfig` + `RateLimitConfig` — 30 lines
6. All 10 AI controllers — ~50 lines
7. `UserService`, `ConversationService`, `FeedbackCollector`, `SearchCacheService` — ~100 lines
8. `MetadataEnricher`, `MetadataFilterBuilder` — ~70 lines
9. `ErrorResponse`, `GlobalExceptionHandler` — 30 lines

### Phase 2 — Fill Gaps (~500 lines)

10. `AiFeatureService` (add remaining 5 features) — ~30 lines
11. `EmbeddingService`, `EmbeddingCacheAdapter` — ~30 lines
12. `ChunkingService`, `CodeAwareSplitter`, `HeadingAwareSplitter` — ~80 lines
13. `RetrievalService` — ~56 lines
14. `PromptTemplateService` — ~60 lines
15. `JwtAuthFilter`, `SecurityConfig` — ~70 lines
16. `CitationExtractor` — ~52 lines
17. `MarkdownConnector`, `PdfConnector` — ~50 lines
18. `ConversationCacheService`, `ContextBuilder` — ~14 lines
19. `IngestionPublisher`, `StatusPublisher`, `DlqConsumer` — ~62 lines
20. Kafka configs — ~38 lines

### Phase 3 — Hard Parts (~550 lines)

21. `ChatService` — 127 lines (core orchestrator)
22. `LlmAdapter` — 54 lines
23. `VoyageEmbeddingAdapter` — 54 lines
24. `CohereRerankingAdapter` — 73 lines
25. `IngestionConsumer` — 71 lines
26. `SearchController` — 52 lines
27. `SourceController` — 35 lines
28. `VectorStoreWriter` — 54 lines
29. `ChatController`, `ConversationController`, `FeedbackController` — 32 lines
30. Other connectors (Confluence, Jira, Web) — ~250 lines

---

## Test Patterns to Follow

### DTO Tests (trivial)
```java
@Test void constructsCorrectly() {
    var req = new ChatRequest("hello", UUID.randomUUID());
    assertEquals("hello", req.message());
    assertNotNull(req.conversationId());
}
```

### Controller Tests (WebTestClient)
```java
@WebFluxTest(ArchitectureController.class)
class ArchitectureControllerTest {
    @Autowired WebTestClient web;
    @MockBean AiFeatureService service;

    @Test void returnsResult() {
        when(service.generateArchitecture(any())).thenReturn(new AiResponse("arch"));
        web.post().uri("/api/v1/ai/architecture")
            .bodyValue(new AiRequest("prompt", null))
            .exchange()
            .expectStatus().isOk()
            .expectBody().jsonPath("$.result").isEqualTo("arch");
    }
}
```

### Service Tests (mocked deps)
```java
@ExtendWith(MockitoExtension.class)
class ConversationServiceTest {
    @Mock ConversationRepository repo;
    @Mock MessageRepository msgRepo;
    @InjectMocks ConversationService service;

    @Test void createsConversation() {
        when(repo.save(any())).thenAnswer(i -> i.getArgument(0));
        var conv = service.createConversation(userId, "test");
        assertEquals("test", conv.getTitle());
        verify(repo).save(any());
    }
}
```

### Integration Tests (Testcontainers)
```java
// Already existing: ApplicationIntegrationTest in eka-test
// Add test cases for each scenario to existing nested classes
```
