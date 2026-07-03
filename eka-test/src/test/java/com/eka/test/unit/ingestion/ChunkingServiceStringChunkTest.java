package com.eka.test.unit.ingestion;

import com.eka.ingestion.application.service.ChunkingService;
import com.eka.ingestion.application.service.CodeAwareSplitter;
import com.eka.ingestion.application.service.HeadingAwareSplitter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ChunkingServiceStringChunkTest {
    private final ChunkingService svc = new ChunkingService(new CodeAwareSplitter(), new HeadingAwareSplitter());
    @Test void chunksText() { assertFalse(svc.chunk("Hello world").isEmpty()); }
    @Test void chunksLongText() { assertTrue(svc.chunk("x".repeat(5000)).size() >= 2); }
}
