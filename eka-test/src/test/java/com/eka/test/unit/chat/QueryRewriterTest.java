package com.eka.test.unit.chat;

import com.eka.chat.application.service.QueryRewriter;
import com.eka.common.domain.port.LlmPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QueryRewriterTest {

    @Test
    void rewritesQueryWithHyde() {
        LlmPort llm = (system, user) -> Flux.just("hypothetical answer about auth flow");
        var rewriter = new QueryRewriter(llm);
        String result = rewriter.rewrite("how does auth work?").block();
        assertNotNull(result);
        assertTrue(result.contains("auth"));
    }

    @Test
    void returnsNotEmptyForShortQuery() {
        LlmPort llm = (system, user) -> Flux.just("short answer");
        var rewriter = new QueryRewriter(llm);
        assertFalse(rewriter.rewrite("test").block().isBlank());
    }

    @Test
    void fallsBackOnLlmError() {
        LlmPort llm = (system, user) -> Flux.error(new RuntimeException("boom"));
        var rewriter = new QueryRewriter(llm);
        assertEquals("test", rewriter.rewrite("test").block());
    }
}
