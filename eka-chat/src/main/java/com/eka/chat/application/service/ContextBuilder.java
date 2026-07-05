package com.eka.chat.application.service;

import com.eka.common.application.dto.ChunkResult;
import com.eka.common.domain.model.Message;
import com.eka.common.domain.port.LlmPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.stream.Collectors;

@Component
public class ContextBuilder {

    private final int tokenBudget;
    private final int summarizeAfterTurns;
    private final LlmPort llmPort;

    public ContextBuilder(
            @Value("${eka.context.token-budget:12000}") int tokenBudget,
            @Value("${eka.context.summarize-after-turns:10}") int summarizeAfterTurns,
            LlmPort llmPort) {
        this.tokenBudget = tokenBudget;
        this.summarizeAfterTurns = summarizeAfterTurns;
        this.llmPort = llmPort;
    }

    public Mono<String> build(List<ChunkResult> chunks, List<Message> history) {
        int maxChars = tokenBudget * 4;
        String knowledgeBlock = buildKnowledgeBlock(chunks, maxChars);

        // Conversation summarization for long histories
        if (history.size() > summarizeAfterTurns * 2) {
            int keep = summarizeAfterTurns;
            List<Message> toSummarize = history.subList(0, history.size() - keep);
            List<Message> recent = history.subList(history.size() - keep, history.size());
            return summarizeConversation(toSummarize)
                    .map(summary -> {
                        StringBuilder sb = new StringBuilder();
                        sb.append("Earlier conversation summary: ").append(summary).append("\n\n");
                        sb.append("Recent messages:\n");
                        for (Message m : recent) {
                            sb.append(m.getRole()).append(": ")
                                    .append(m.getContent(), 0, Math.min(m.getContent().length(), 200))
                                    .append("\n");
                        }
                        sb.append("\n").append(knowledgeBlock);
                        return sb.toString();
                    });
        }
        return Mono.just(knowledgeBlock);
    }

    private String buildKnowledgeBlock(List<ChunkResult> chunks, int maxChars) {
        StringBuilder sb = new StringBuilder();
        sb.append("Here is the relevant context from the knowledge base:\n\n");
        for (int i = 0; i < chunks.size(); i++) {
            ChunkResult chunk = chunks.get(i);
            String related = chunk.metadata().getOrDefault("relatedEntities", "");
            String relatedLine = related.isEmpty() ? "" : "  Related: " + related + "\n";
            String entry = String.format("[%d] %s\n%s%s\n",
                    i + 1,
                    chunk.metadata().getOrDefault("filePath", "unknown"),
                    relatedLine,
                    chunk.content());
            if (sb.length() + entry.length() > maxChars) break;
            sb.append(entry);
        }

        sb.append("\nAnswer the user question based on the context above. ");
        sb.append("Cite your sources using [1], [2], etc. ");
        sb.append("If the context doesn't contain the answer, say so.");
        return sb.toString();
    }

    private Mono<String> summarizeConversation(List<Message> messages) {
        String text = messages.stream()
                .map(m -> m.getRole() + ": " + m.getContent().substring(0, Math.min(m.getContent().length(), 500)))
                .collect(Collectors.joining("\n"));
        String system = "Summarize the key technical context from this conversation history concisely.";
        return llmPort.stream(system, text)
                .collectList()
                .map(tokens -> String.join("", tokens))
                .onErrorResume(e -> Mono.just("(summary unavailable)"));
    }
}
