package com.eka.test.unit.ingestion;

import com.eka.ingestion.application.service.CodeAwareSplitter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class CodeAwareSplitterEdgeTest {
    private final CodeAwareSplitter splitter = new CodeAwareSplitter();

    @Test void oversizedChunkIsSplit() {
        var code = "public class Huge {\n    public void big() {\n        // " + "x".repeat(2100) + "\n    }\n}";
        assertTrue(splitter.split(code, "java").size() >= 2);
    }

    @Test void emptyCodeSplitsToEmpty() { assertTrue(splitter.split("", "java").isEmpty()); }
}
