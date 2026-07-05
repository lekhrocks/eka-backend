package com.eka.test.unit.retrieval;

import com.eka.common.application.dto.ChunkResult;
import com.eka.retrieval.infrastructure.ai.CohereRerankingAdapter;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CohereRerankingAdapterTest {

    @Test void returnsCandidatesWhenNoKey() {
        var result = new CohereRerankingAdapter("", "rerank-english-v3.0").rerank("query",
            List.of(new ChunkResult(UUID.randomUUID(), "content", 0.5, Map.of())), 5);
        assertEquals(1, result.size());
    }

    @Test void returnsEmptyWhenNoCandidates() {
        assertTrue(new CohereRerankingAdapter("some-key", "rerank-english-v3.0").rerank("query", List.of(), 5).isEmpty());
    }
}
