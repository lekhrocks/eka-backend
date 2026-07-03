package com.eka.test.unit.ingestion;

import com.eka.common.domain.model.Document;
import com.eka.ingestion.application.service.ChunkingService;
import com.eka.ingestion.application.service.CodeAwareSplitter;
import com.eka.ingestion.application.service.HeadingAwareSplitter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkingServiceEdgeTest {
    private final ChunkingService svc = new ChunkingService(new CodeAwareSplitter(), new HeadingAwareSplitter());

    @Test void minimalContentReturnsOne() {
        assertEquals(1, svc.chunk(Document.builder().title("t").content("Short").build()).size());
    }

    @Test void javaCodeUsesCodeAwareSplitter() {
        var doc = Document.builder().title("C.java").language("java")
            .content("public class T {\n    public void m1() { int x = 1; }\n}").build();
        var chunks = svc.chunk(doc);
        assertFalse(chunks.isEmpty());
        assertTrue(chunks.stream().anyMatch(c -> c.getSection() != null && c.getSection().contains("m1")));
    }

    @Test void markdownUsesHeadingSplitter() {
        var chunks = svc.chunk(Document.builder().title("D.md").fileType("md")
            .content("# Intro\nHello.\n# Details\nMore.").build());
        assertFalse(chunks.isEmpty());
    }

    @Test void stringOverloadChunksText() {
        assertFalse(svc.chunk("Hello world").isEmpty());
    }

    @Test void stringOverloadChunksLongText() {
        assertTrue(svc.chunk("x".repeat(5000)).size() >= 2);
    }

    @Test void confluenceLanguagePath() {
        var chunks = svc.chunk(Document.builder().title("C").language("confluence")
            .content("# Section\nContent").build());
        assertFalse(chunks.isEmpty());
    }
}
