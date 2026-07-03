package com.eka.test.unit.ingestion;

import com.eka.ingestion.application.service.HeadingAwareSplitter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeadingAwareSplitterTest {

    private final HeadingAwareSplitter splitter = new HeadingAwareSplitter();

    @Test
    void splitWithNoHeadingsShouldReturnOneChunk() {
        var result = splitter.split("Plain text content without any headings.");
        assertEquals(1, result.size());
        assertEquals("Plain text content without any headings.", result.get(0).getContent());
    }

    @Test
    void splitWithHeadingsShouldCreateSections() {
        String content = "# Introduction\n\nIntro text\n\n## Details\n\nDetail text";
        var result = splitter.split(content);
        assertTrue(result.size() >= 2);
    }

    @Test
    void splitWithNullContentShouldReturnEmpty() {
        assertTrue(splitter.split(null).isEmpty());
    }

    @Test
    void splitWithBlankContentShouldReturnEmpty() {
        assertTrue(splitter.split("  ").isEmpty());
    }

    @Test
    void splitWithHeadingShouldSetSection() {
        String content = "# Overview\n\nDescription here.";
        var result = splitter.split(content);
        assertEquals("Overview", result.get(0).getSection());
    }

    @Test
    void splitWithMultipleHeadingsShouldReturnMultipleChunks() {
        String content = "# H1\n\nBody1\n\n## H2\n\nBody2\n\n### H3\n\nBody3";
        var result = splitter.split(content);
        assertTrue(result.size() >= 3);
    }

    @Test
    void splitWithOversizedSectionShouldCreateMultipleChunks() {
        String content = "# Big Section\n\n" + "A".repeat(5000);
        var result = splitter.split(content);
        assertTrue(result.size() >= 3);
    }
}
