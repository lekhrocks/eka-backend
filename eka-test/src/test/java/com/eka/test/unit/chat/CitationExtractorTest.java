package com.eka.test.unit.chat;

import com.eka.chat.application.service.CitationExtractor;
import com.eka.common.application.dto.ChunkResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CitationExtractorTest {

    private final CitationExtractor extractor = new CitationExtractor();

    @Test
    void extractsCitationsFromMarkers() {
        var chunks = List.of(
            new ChunkResult(UUID.randomUUID(), "content a", 0.9, Map.of("filePath", "/a.java", "repository", "repo")),
            new ChunkResult(UUID.randomUUID(), "content b", 0.8, Map.of("filePath", "/b.java", "repository", "repo"))
        );
        var citations = extractor.extract("See [1] and [2] for details", chunks);
        assertEquals(2, citations.size());
    }

    @Test
    void noMarkersReturnsAllChunks() {
        var chunks = List.of(
            new ChunkResult(UUID.randomUUID(), "content a", 0.9, Map.of("filePath", "/a.java")),
            new ChunkResult(UUID.randomUUID(), "content b", 0.8, Map.of("filePath", "/b.java"))
        );
        var citations = extractor.extract("Just some text without markers", chunks);
        assertEquals(2, citations.size());
    }

    @Test
    void emptyChunksReturnsEmpty() {
        assertTrue(extractor.extract("Some answer", List.of()).isEmpty());
    }

    @Test
    void blankAnswerReturnsEmpty() {
        var chunks = List.of(new ChunkResult(UUID.randomUUID(), "content", 0.9, Map.of()));
        assertTrue(extractor.extract("   ", chunks).isEmpty());
    }
}
