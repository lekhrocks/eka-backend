package com.eka.chat.application.service;

import com.eka.chat.infrastructure.cache.SearchCacheService;
import com.eka.common.application.dto.ChatRequest;
import com.eka.common.application.dto.ChunkResult;
import com.eka.common.application.dto.Citation;
import com.eka.common.domain.enums.Intent;
import com.eka.common.domain.model.Message;
import com.eka.common.domain.port.LlmPort;
import com.eka.common.util.Sha256Utils;
import com.eka.retrieval.application.service.RetrievalService;
import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final Encoding TOKENIZER = Encodings.newLazyEncodingRegistry().getEncoding(
            com.knuddels.jtokkit.api.EncodingType.CL100K_BASE);
    private static final java.time.Duration CHAT_CACHE_TTL = java.time.Duration.ofSeconds(30);

    private final IntentDetector intentDetector;
    private final RetrievalService retrievalService;
    private final ContextBuilder contextBuilder;
    private final PromptBuilder promptBuilder;
    private final LlmPort llmAdapter;
    private final ConversationService conversationService;
    private final ConversationCacheService conversationCacheService;
    private final QueryRewriter queryRewriter;
    private final LlmRouter llmRouter;
    private final CitationExtractor citationExtractor;
    private final ObjectMapper objectMapper;
    private final MeterRegistry meterRegistry;
    private final SearchCacheService chatCache;

    private Counter tokensCounter;
    private Timer requestTimer;

    @PostConstruct
    void init() {
        tokensCounter = Counter.builder("eka.chat.tokens.used")
                .description("Total LLM tokens consumed (estimated)")
                .register(meterRegistry);
        requestTimer = Timer.builder("eka.chat.request.duration")
                .description("Chat request latency")
                .tag("intent", "all")
                .register(meterRegistry);
    }

    public Flux<String> streamTokens(ChatRequest request, String userId) {
        UUID convId = request.conversationId() != null
                ? request.conversationId() : UUID.randomUUID();
        String title = request.message().substring(0, Math.min(request.message().length(), 100));

        // Build the prompting context reactively, then stream tokens.
        return buildContext(request, userId, convId)
                .flatMapMany(ctx -> {
                    AtomicReference<StringBuilder> answerBuilder = new AtomicReference<>(new StringBuilder());
                    Instant start = ctx.start();

                    // Semantic cache: identical prompt within 30s returns cached response
                    String cacheKey = "chat:" + Sha256Utils.sha256(ctx.system() + "|" + ctx.fullPrompt() + "|" + ctx.provider());
                    var cached = chatCache.get(cacheKey, "text", 1, String.class);
                    if (cached.isPresent()) {
                        log.debug("Chat cache hit for {}", cacheKey);
                        return Flux.just(cached.get());
                    }

                    return llmAdapter.stream(ctx.system(), ctx.fullPrompt(), ctx.provider())
                            .doOnNext(token -> answerBuilder.get().append(token))
                            .doOnComplete(() -> {
                                String answer = answerBuilder.get().toString();
                                if (answer.isBlank()) return; // nothing to persist
                                chatCache.set(cacheKey, "text", 1, answer, CHAT_CACHE_TTL);
                                long latencyMs = Duration.between(start, Instant.now()).toMillis();
                                int estimatedTokens = TOKENIZER.countTokens(answer);
                                tokensCounter.increment(estimatedTokens);
                                persistChatExchange(request, convId, userId, title,
                                        answer, ctx.chunks(), estimatedTokens, (int) latencyMs);
                            })
                            .doOnCancel(() -> log.info("Chat stream cancelled by client for convId={}", convId))
                            .doFinally(sig -> requestTimer.record(
                                    Duration.between(start, Instant.now()).toMillis(), java.util.concurrent.TimeUnit.MILLISECONDS));
                });
    }

    /**
     * Build retrieval context, history, system prompt, and select provider — all composed
     * off the event loop (blocking JPA/Redis/embedding intent call run on boundedElastic).
     */
    private Mono<ChatContext> buildContext(ChatRequest request, String userId, UUID convId) {
        return Mono.defer(() -> intentDetector.detect(request.message())
                    .flatMap(it -> {
                        Mono<String> queryMono = (it == Intent.ARCHITECTURE_QUERY || it == Intent.LOG_ANALYSIS)
                                ? queryRewriter.rewrite(request.message())
                                : Mono.just(request.message());

                        return queryMono.flatMap(query ->
                                retrievalService.retrieveHybrid(query, 8)
                                        .flatMap(chunks ->
                                            conversationCacheService.getHistory(convId)
                                                .flatMap(history -> {
                                                    String historyStr = formatHistory(history);
                                                    String system = promptBuilder.buildSystem(it);
                                                    String provider = llmRouter.selectProvider(it, userId);
                                                    return contextBuilder.build(chunks, history)
                                                            .map(context -> {
                                                                String fullPrompt = context + "\n\n" + historyStr
                                                                        + "\nUser question: " + request.message();
                                                                return new ChatContext(system, fullPrompt, provider,
                                                                        chunks, Instant.now());
                                                            });
                                                })));
                    }))
                .subscribeOn(Schedulers.boundedElastic());
    }

    /** Persist the exchange reactively on boundedElastic — never blocks the stream terminal signal. */
    private void persistChatExchange(ChatRequest request, UUID convId, String userId,
                                      String title, String answer, List<ChunkResult> chunks,
                                      int tokensUsed, int latencyMs) {
        List<Citation> citations = citationExtractor.extract(answer, chunks);
        String citationsJson = citationsToJson(citations);
        Mono.fromRunnable(() -> conversationService.persistChatExchange(
                        convId, UUID.fromString(userId), title,
                        request.message(), answer, citationsJson, tokensUsed, latencyMs))
                .subscribeOn(Schedulers.boundedElastic())
                .doOnError(e -> log.error("FAILED to persist chat exchange convId={} userId={}: {}", convId, userId, e.getMessage()))
                .onErrorComplete()
                .subscribe();
    }

    /** Build citations from the LLM answer by parsing inline [N] references. */
    public List<Citation> buildCitations(String answer, List<ChunkResult> chunks) {
        return citationExtractor.extract(answer, chunks);
    }

    /** Legacy overload — returns citations for all chunks (used where answer is unavailable). */
    public List<Citation> buildCitations(List<ChunkResult> chunks) {
        return citationExtractor.extract("", chunks);
    }

    private String formatHistory(List<Message> history) {
        if (history.isEmpty()) return "";
        return history.stream()
                .map(m -> m.getRole() + ": " + truncate(m.getContent(), 200))
                .collect(Collectors.joining("\n", "Conversation history:\n", "\n"));
    }

    // ponytail: truncate at word boundary with ellipsis to avoid mangling context
    private static String truncate(String s, int max) {
        if (s == null || s.length() <= max) return s == null ? "" : s;
        int cut = s.lastIndexOf(' ', max);
        return s.substring(0, cut > 0 ? cut : max) + "…";
    }

    private String citationsToJson(List<Citation> citations) {
        try {
            return objectMapper.writeValueAsString(citations);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }

    private record ChatContext(String system, String fullPrompt,
                                String provider, List<ChunkResult> chunks, Instant start) {}
}
