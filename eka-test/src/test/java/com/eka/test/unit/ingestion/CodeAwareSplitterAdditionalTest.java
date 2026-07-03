package com.eka.test.unit.ingestion;

import com.eka.ingestion.application.service.CodeAwareSplitter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CodeAwareSplitterAdditionalTest {
    private final CodeAwareSplitter splitter = new CodeAwareSplitter();

    @Test void supportsJavaAndPython() {
        assertTrue(splitter.supports("java"));
        assertTrue(splitter.supports("python"));
        assertTrue(splitter.supports("typescript"));
        assertTrue(splitter.supports("javascript"));
        assertFalse(splitter.supports("ruby"));
        assertFalse(splitter.supports("go"));
    }

    @Test void splitReturnsAtLeastOneChunkForContent() {
        assertFalse(splitter.split("def foo(): pass", "python").isEmpty());
    }

    @Test void emptyContentReturnsEmpty() {
        assertTrue(splitter.split("", "java").isEmpty());
    }
}
