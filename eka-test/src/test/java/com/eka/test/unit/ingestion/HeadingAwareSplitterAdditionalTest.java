package com.eka.test.unit.ingestion;

import com.eka.ingestion.application.service.HeadingAwareSplitter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HeadingAwareSplitterAdditionalTest {
    private final HeadingAwareSplitter splitter = new HeadingAwareSplitter();

    @Test void nullContentReturnsEmpty() { assertTrue(splitter.split(null).isEmpty()); }
    @Test void blankContentReturnsEmpty() { assertTrue(splitter.split("   ").isEmpty()); }
    @Test void oversizedSectionIsSplit() {
        var chunks = splitter.split("# Big\n" + "x".repeat(3000));
        assertTrue(chunks.size() >= 2);
    }
    @Test void consecutiveHeadingsWithoutBody() {
        var chunks = splitter.split("# H1\n## H2\n### H3\n");
        assertFalse(chunks.isEmpty());
    }
}
