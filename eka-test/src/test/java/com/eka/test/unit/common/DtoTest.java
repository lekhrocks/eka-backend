package com.eka.test.unit.common;

import com.eka.common.application.dto.AiRequest;
import com.eka.common.application.dto.AiResponse;
import com.eka.common.application.dto.ChatRequest;
import com.eka.common.application.dto.ChatResponse;
import com.eka.common.application.dto.ChunkResult;
import com.eka.common.application.dto.Citation;
import com.eka.common.application.dto.IngestionRequestEvent;
import com.eka.common.application.dto.IngestionStatusDto;
import com.eka.common.application.dto.IngestionStatusEvent;
import com.eka.common.application.dto.SearchRequest;
import com.eka.common.application.dto.SearchResult;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DtoTest {

    @Test
    void chatRequestShouldHoldValues() {
        var req = new ChatRequest("hello", UUID.randomUUID());
        assertEquals("hello", req.message());
        assertNotNull(req.conversationId());
    }

    @Test
    void chatResponseShouldHoldValues() {
        var resp = new ChatResponse("answer", List.of(), UUID.randomUUID());
        assertEquals("answer", resp.answer());
    }

    @Test
    void aiRequestShouldHoldValues() {
        var req = new AiRequest("prompt", Map.of("key", "val"));
        assertEquals("prompt", req.prompt());
        assertEquals("val", req.context().get("key"));
    }

    @Test
    void aiResponseShouldHoldValues() {
        var resp = new AiResponse("result");
        assertEquals("result", resp.result());
    }

    @Test
    void searchRequestShouldHaveDefaults() {
        var req = new SearchRequest();
        assertEquals(0, req.page());
        assertEquals(10, req.size());
    }

    @Test
    void searchResultShouldHoldValues() {
        var result = new SearchResult(List.of(), 100L, 1);
        assertEquals(100L, result.totalHits());
        assertEquals(1, result.page());
    }

    @Test
    void chunkResultShouldHoldValues() {
        var id = UUID.randomUUID();
        var cr = new ChunkResult(id, "content", 0.95, Map.of("filePath", "test.java"));
        assertEquals(id, cr.chunkId());
        assertEquals("content", cr.content());
        assertEquals(0.95, cr.score());
    }

    @Test
    void citationShouldHoldValues() {
        var id = UUID.randomUUID();
        var cit = new Citation(id, "title", "/path", "repo", "snippet", "url");
        assertEquals(id, cit.chunkId());
        assertEquals("title", cit.title());
        assertEquals("repo", cit.repository());
    }

    @Test
    void ingestionRequestEventShouldHoldValues() {
        var event = new IngestionRequestEvent(
                UUID.randomUUID(), "GITHUB", "admin", Instant.now());
        assertNotNull(event.sourceId());
        assertEquals("GITHUB", event.sourceType());
    }

    @Test
    void ingestionStatusEventShouldSetTimestamp() {
        var event = new IngestionStatusEvent(
                UUID.randomUUID(), UUID.randomUUID(), "DONE", 10, 10, null);
        assertNotNull(event.timestamp());
    }

    @Test
    void ingestionStatusDtoShouldHoldValues() {
        var dto = new IngestionStatusDto(
                UUID.randomUUID(), UUID.randomUUID(), "PROCESSING", 10, 5, null);
        assertEquals("PROCESSING", dto.status());
        assertEquals(10, dto.totalChunks());
    }
}
