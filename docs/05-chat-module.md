# EKA Chat Module — RAG Chat & AI Features

**Module:** `eka-chat`  
**Package:** `com.eka.chat`  
**Primary function:** Retrieval-Augmented Generation (RAG) chat with streaming, intent detection, query rewriting, and
AI feature endpoints

---

## Architecture

```mermaid
flowchart TB
    subgraph "Chat Controller (eka-web)"
        CC[ChatController<br/>POST /api/v1/chat]
    end

    subgraph "eka-chat Core"
        CS[ChatService]
        ID[IntentDetector]
        QR[QueryRewriter]
        CB[ContextBuilder]
        PB[PromptBuilder]
        LR[LlmRouter]
        CE[CitationExtractor]
        CV[ConversationService]
        CCache[ConversationCacheService]
        QueryCache[SearchCacheService]
        PTS[PromptTemplateService]
        FC[FeedbackCollector]
    end

    subgraph "AI Features"
        AFS[AiFeatureService]
    end

    subgraph "eka-retrieval"
        RS[RetrievalService]
    end

    subgraph "eka-common Ports"
        LP[LlmPort]
    end

    subgraph "LLM Adapters (eka-chat)"
        LA[LlmAdapter<br/>Spring AI]
    end

    subgraph "Infrastructure"
        PG[(PostgreSQL)]
        Redis[(Redis)]
    end

    subgraph "External LLMs"
        Claude[Anthropic Claude]
        GPT[OpenAI GPT]
        Ollama[Ollama]
    end

    subgraph "eka-web Admin"
        PTC[PromptTemplateController]
    end

    CC --> CS
    CS --> ID
    CS --> QR
    CS --> CB
    CS --> PB
    CS --> LR
    CS --> CE
    CS --> CV
    CS --> CCache
    CS --> RS
    CS --> LP
    CS --> FC

    PB --> PTS
    PTS --> Redis
    PTS --> PG

    CCache --> Redis
    CCache --> PG

    RS --> QueryCache
    QueryCache --> Redis

    LP --> LA
    LA --> Claude
    LA --> GPT
    LA --> Ollama

    CV --> PG
    FC --> PG

    PTC --> PTS
```

---

## Chat Flow: End-to-End

```mermaid
sequenceDiagram
    participant User
    participant CC as ChatController
    participant CS as ChatService
    participant ID as IntentDetector
    participant QR as QueryRewriter
    participant RS as RetrievalService
    participant CB as ContextBuilder
    participant CV as ConversationService
    participant CCache as ConversationCache
    participant LR as LlmRouter
    participant LA as LlmAdapter
    participant CE as CitationExtractor

    User->>CC: POST /api/v1/chat (message, conversationId?)
    
    CC->>CS: streamTokens(ChatRequest, userId)
    
    alt New conversation
        CS->>CV: createConversation(userId, "New Chat")
        CV-->>CS: Conversation
    end
    
    CS->>ID: detect(message)
    ID-->>CS: Intent enum
    
    alt ARCHITECTURE_QUERY or LOG_ANALYSIS
        CS->>QR: rewrite(message)
        QR->>LA: HyDE + step-back prompting
        LA-->>QR: Expanded query
        QR-->>CS: Rewritten query
    end
    
    CS->>RS: retrieveHybrid(query, topK=8)
    RS-->>CS: List<ChunkResult>
    
    CS->>CCache: getHistory(conversationId)
    CCache->>Redis: Get cached history
    alt Cache miss
        CCache->>CV: getMessages(conversationId)
        CV-->>CCache: List<Message>
        CCache->>Redis: Cache messages
    end
    CCache-->>CS: List<Message>
    
    CS->>CB: build(chunks, history)
    CB-->>CS: Context block with [1]...[N] references
    
    CS->>LR: selectProvider(intent, length)
    LR-->>CS: provider name
    
    CS->>PB: buildSystem(intent)
    PB->>PTS: getTemplate(intent.name)
    PTS-->>PB: Template from DB/Redis
    PB-->>CS: System prompt
    
    CS->>LA: stream(system, user + context)
    LA->>LA: Lookup ChatClient for provider
    
    alt Provider available
        LA->>+Provider: stream response
        Provider-->>-LA: Flux<String> tokens
    else Not found
        LA->>LA: Use fallback client
    end
    
    LA-->>CS: Flux<String> tokens
    
    CS-->>CC: Flux<String> (SSE)
    CC-->>User: text/event-stream
    
    Note over CS,CC: On complete
    
    CS->>CE: extract(answer, chunks)
    CE-->>CS: List<Citation>
    
    CS->>CV: persist user message + assistant message (with citations, tokens, latency)
    CS->>CCache: addMessage(conversationId, user + assistant)
    CS->>CS: Record metrics (tokens, latency)
```

---

## Service Details

### ChatService

The central orchestrator with 11 injected dependencies. Handles:

- Intent-based query classification
- Query rewriting (HyDE + step-back)
- Hybrid retrieval (vector + FTS)
- Context assembly with conversation history
- LLM provider selection
- Streaming token response
- Citation extraction
- Conversation persistence (user + assistant messages)
- Micrometer metrics (token counter, request timer)

### IntentDetector

Two-stage intent classification:

```mermaid
flowchart LR
    Q[User Query] --> Regex{Keyword Match?}
    Regex --> |LOG_PATTERN| Log[LOG_ANALYSIS]
    Regex --> |API_PATTERN| API[API_QUERY]
    Regex --> |CODE_PATTERN| Code[CODE_QUERY]
    Regex --> |ARCHITECTURE_PATTERN| Arch[ARCHITECTURE_QUERY]
    Regex --> |DOC_PATTERN| Doc[DOCUMENT_QA]
    Regex --> |No match| LLM[LLM Fallback synchronous block]
    LLM --> Intent[Intent enum]
```

### QueryRewriter

Applies two retrieval-augmentation techniques:

1. **HyDE (Hypothetical Document Embedding):** LLM generates hypothetical answer
2. **Step-back prompting:** LLM generates broader question
3. **Combines:** `stepback + original + HyDE_answer` → expanded query for retrieval

### ContextBuilder

Assembles retrieved chunks and conversation history into LLM context:

- Summarizes conversation if > 20 messages (using LLM)
- Formats chunks as `[1] filePath\ncontent\n\n[2] ...` for source grounding
- Configurable token budget (default 12000)

### PromptBuilder

Two-tier prompt retrieval:

1. Redis cache → DB (`prompt_templates` table)
2. Fallback to hardcoded system prompts per intent

### LlmRouter

Provider selection strategy:

| Condition                           | Provider            |
|-------------------------------------|---------------------|
| Intent-specific override configured | Specified override  |
| GENERAL intent, message < 200 chars | OpenAI (cheaper)    |
| Everything else                     | Default (Anthropic) |

### LlmAdapter

Wraps Spring AI `ChatClient` for three providers:

- **OpenAI:** `OpenAiChatModel` auto-config
- **Anthropic:** `AnthropicChatModel` auto-config
- **Ollama:** `OllamaChatModel` auto-config

Conditional (`@ConditionalOnMissingBean(LlmPort.class)`) so tests can mock.

### CitationExtractor

Parses `[1]`, `[2]`, etc. markers from LLM response:

- Maps numbered references back to original chunks
- De-duplicates via LinkedHashMap
- Fallback: if no markers, cites all chunks

---

## AI Feature Endpoints

| Endpoint                           | Feature                              | Extra Context            |
|------------------------------------|--------------------------------------|--------------------------|
| `POST /api/v1/ai/architecture`     | Generate architecture description    | —                        |
| `POST /api/v1/ai/sequence-diagram` | Generate Mermaid.js sequence diagram | —                        |
| `POST /api/v1/ai/log-analysis`     | Analyze log output                   | `logs`                   |
| `POST /api/v1/ai/generate-tests`   | Generate API tests                   | `endpoint`, `language`   |
| `POST /api/v1/ai/generate-client`  | Generate API client code             | `baseUrl`, `language`    |
| `POST /api/v1/ai/review-pr`        | Review pull request diff             | `diff`, `repository`     |
| `POST /api/v1/ai/compare-apis`     | Compare two API specs                | specB in context map     |
| `POST /api/v1/ai/explain-api`      | Explain API endpoint                 | `endpoint`               |
| `POST /api/v1/ai/generate-postman` | Generate Postman collection          | `endpoint`, `baseUrl`    |
| `POST /api/v1/ai/summarize-repo`   | Summarize repository                 | `repository`, `language` |

All return `ResponseEntity<AiResponse>` and use `AiFeatureService` which calls `LlmPort` synchronously (blocking).

---

## Caching Architecture

```mermaid
flowchart LR
    subgraph "Chat Cache"
        ConvCache[ConversationCache<br/>Redis TTL: 1 hour<br/>Max: 20 msgs/key]
        SearchCache[SearchCache<br/>Redis TTL: 10 min<br/>Key: sha256 of query+mode+size]
        PromptCache[PromptTemplate Cache<br/>Redis TTL: 1 hour<br/>Key: promt name]
    end

    subgraph "Embedding Cache"
        EmbCache[EmbeddingCache<br/>Redis TTL: 7 days<br/>Key: sha256 of text]
    end
```

## Feedback Collection

Feedback is dual-purpose:

1. **User feedback** (`feedback` table): rating + comment on messages
2. **Reranker signals** (`reranker_signals` table): query + chunk_ids + clicked chunk + rating
    - Explicit: user submits rating
    - Implicit: user clicks a specific search result
