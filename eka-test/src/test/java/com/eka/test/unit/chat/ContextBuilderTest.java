package com.eka.test.unit.chat;

import com.eka.chat.application.service.ContextBuilder;
import com.eka.common.application.dto.ChunkResult;
import com.eka.common.domain.model.Message;
import com.eka.common.domain.port.LlmPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ContextBuilderTest {

    private final LlmPort mockLlm = (system, user) -> Flux.just("Mock summary");
    private final ContextBuilder builder = new ContextBuilder(12000, 10, mockLlm);

    @Test
    void buildWithChunksIncludesSources() {
        var chunk = new ChunkResult(UUID.randomUUID(), "some content", 0.5, Map.of("filePath", "Test.java"));
        String result = builder.build(List.of(chunk), List.of()).block();
        assertNotNull(result);
        assertTrue(result.contains("Test.java"));
    }

    @Test
    void buildWithEmptyChunks() {
        String result = builder.build(List.of(), List.of()).block();
        assertNotNull(result);
        assertFalse(result.isBlank());
    }

    @Test
    void buildWithLongHistoryTriggersSummarization() {
        var chunks = List.of(new ChunkResult(UUID.randomUUID(), "content", 0.5, Map.of("filePath", "x.java")));
        var history = List.of(
            Message.builder().role("user").content("Q1").build(),
            Message.builder().role("assistant").content("A1").build(),
            Message.builder().role("user").content("Q2").build(),
            Message.builder().role("assistant").content("A2").build(),
            Message.builder().role("user").content("Q3").build(),
            Message.builder().role("assistant").content("A3").build(),
            Message.builder().role("user").content("Q4").build(),
            Message.builder().role("assistant").content("A4").build(),
            Message.builder().role("user").content("Q5").build(),
            Message.builder().role("assistant").content("A5").build(),
            Message.builder().role("user").content("Q6").build(),
            Message.builder().role("assistant").content("A6").build(),
            Message.builder().role("user").content("Q7").build(),
            Message.builder().role("assistant").content("A7").build(),
            Message.builder().role("user").content("Q8").build(),
            Message.builder().role("assistant").content("A8").build(),
            Message.builder().role("user").content("Q9").build(),
            Message.builder().role("assistant").content("A9").build(),
            Message.builder().role("user").content("Q10").build(),
            Message.builder().role("assistant").content("A10").build(),
            Message.builder().role("user").content("Q11").build(),
            Message.builder().role("assistant").content("A11").build()
        );
        String result = builder.build(chunks, history).block();
        assertTrue(result.contains("summary") || result.contains("Summary"));
    }
}
