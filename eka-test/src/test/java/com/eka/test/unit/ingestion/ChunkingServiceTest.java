package com.eka.test.unit.ingestion;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.ingestion.application.service.ChunkingService;
import com.eka.ingestion.application.service.CodeAwareSplitter;
import com.eka.ingestion.application.service.HeadingAwareSplitter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChunkingServiceTest {

    @Mock private CodeAwareSplitter codeAwareSplitter;
    @Mock private HeadingAwareSplitter headingAwareSplitter;

    private ChunkingService service;

    @BeforeEach
    void setUp() {
        service = new ChunkingService(codeAwareSplitter, headingAwareSplitter);
    }

    @Test
    void chunkJavaDocumentShouldUseCodeSplitter() {
        when(codeAwareSplitter.supports("java")).thenReturn(true);
        when(codeAwareSplitter.split("code content", "java"))
                .thenReturn(List.of(DocumentChunk.builder().content("chunk").build()));

        var doc = Document.builder()
                .language("java")
                .content("code content")
                .build();

        var result = service.chunk(doc);
        assertFalse(result.isEmpty());
        verify(codeAwareSplitter).split("code content", "java");
        verifyNoInteractions(headingAwareSplitter);
    }

    @Test
    void chunkMarkdownDocumentShouldUseHeadingSplitter() {
        when(headingAwareSplitter.split(anyString()))
                .thenReturn(List.of(DocumentChunk.builder().content("md chunk").build()));

        var doc = Document.builder()
                .fileType("md")
                .content("# Title\nContent")
                .title("Doc Title")
                .build();

        var result = service.chunk(doc);
        assertFalse(result.isEmpty());
        verify(headingAwareSplitter).split(anyString());
    }

    @Test
    void chunkUnknownTypeShouldFallbackToRecursive() {
        var doc = Document.builder()
                .fileType("pdf")
                .content("A".repeat(5000))
                .build();

        var result = service.chunk(doc);
        assertFalse(result.isEmpty());
        assertTrue(result.size() > 1);
    }

    @Test
    void chunkWithEmptyContentShouldReturnEmpty() {
        var result = service.chunk("");
        assertTrue(result.isEmpty());
    }

    @Test
    void chunkWithTextMethodShouldSplitCorrectly() {
        var result = service.chunk("Short text");
        assertFalse(result.isEmpty());
        assertEquals("Short text", result.get(0).getContent());
    }
}
