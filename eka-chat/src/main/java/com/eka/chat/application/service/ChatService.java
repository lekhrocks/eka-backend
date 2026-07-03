package com.eka.chat.application.service;

import com.eka.common.application.dto.ChatRequest;
import com.eka.common.application.dto.ChunkResult;
import com.eka.common.application.dto.Citation;
import com.eka.common.domain.enums.Intent;
import com.eka.common.domain.model.Message;
import com.eka.common.domain.port.LlmPort;
import com.eka.retrieval.application.service.RetrievalService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ChatService {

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

        if (request.conversationId() == null) {
            conversationService.createConversation(
                    UUID.fromString(userId),
                    request.message().substring(0, Math.min(request.message().length(), 100)));
        }

        Intent intent = intentDetector.detect(request.message());

        // Populate MDC for structured log correlation throughout this request
        MDC.put("userId",         userId);
        MDC.put("conversationId", convId.toString());
        MDC.put("intent",         intent.name());

        String query = (intent == Intent.ARCHITECTURE_QUERY || intent == Intent.LOG_ANALYSIS)
                ? queryRewriter.rewrite(request.message())
                : request.message();
        List<ChunkResult> chunks = retrievalService.retrieveHybrid(query, 8);
        List<Message> history = conversationCacheService.getHistory(convId);
        String context = contextBuilder.build(chunks, history);
        String historyStr = formatHistory(history);
        String system = promptBuilder.buildSystem(intent);
        String provider = llmRouter.selectProvider(intent, request.message().length() + context.length());
        String fullPrompt = context + "\n\n" + historyStr + "\nUser question: " + request.message();

        AtomicReference<StringBuilder> answerBuilder = new AtomicReference<>(new StringBuilder());
        Instant start = Instant.now();

        return requestTimer.record(() -> llmAdapter.stream(system, fullPrompt, provider)
                .doOnNext(token -> answerBuilder.get().append(token))
                .doOnTerminate(() -> {
                    String answer = answerBuilder.get().toString();
                    int estimatedTokens = answer.length() / 4;
                    long latencyMs = Duration.between(start, Instant.now()).toMillis();

                    // Update MDC with response-time metrics before the terminal log
                    MDC.put("tokensUsed", String.valueOf(estimatedTokens));
                    MDC.put("latencyMs",  String.valueOf(latencyMs));

                    tokensCounter.increment(estimatedTokens);
                    persistConversation(request, convId, userId, answer, chunks, estimatedTokens, latencyMs);

                    // Clear request-scoped MDC entries
                    MDC.remove("userId");
                    MDC.remove("conversationId");
                    MDC.remove("intent");
                    MDC.remove("tokensUsed");
                    MDC.remove("latencyMs");
                }));
    }

    /** Build citations from the LLM answer by parsing inline [N] references. */
    public List<Citation> buildCitations(String answer, List<ChunkResult> chunks) {
        return citationExtractor.extract(answer, chunks);
    }

    /** Legacy overload — returns citations for all chunks (used where answer is unavailable). */
    public List<Citation> buildCitations(List<ChunkResult> chunks) {
        return citationExtractor.extract("", chunks);
    }

    private void persistConversation(ChatRequest request, UUID convId,
                                      String userId, String answer,
                                      List<ChunkResult> chunks,
                                      int tokensUsed, long latencyMs) {
        Message userMsg = conversationService.addMessage(convId, "user", request.message(), null, null, null);
        conversationCacheService.addMessage(convId, userMsg);

        // Use CitationExtractor to identify only the chunks the LLM actually cited
        List<Citation> citations = citationExtractor.extract(answer, chunks);
        Message asstMsg = conversationService.addMessage(convId, "assistant", answer,
                citationsToJson(citations), tokensUsed, (int) latencyMs);
        conversationCacheService.addMessage(convId, asstMsg);
    }

    private String formatHistory(List<Message> history) {
        if (history.isEmpty()) return "";
        return history.stream()
                .map(m -> m.getRole() + ": " + m.getContent().substring(0, Math.min(m.getContent().length(), 200)))
                .collect(Collectors.joining("\n", "Conversation history:\n", "\n"));
    }

    private String citationsToJson(List<Citation> citations) {
        try {
            return objectMapper.writeValueAsString(citations);
        } catch (JsonProcessingException e) {
            return "[]";
        }
    }
}
