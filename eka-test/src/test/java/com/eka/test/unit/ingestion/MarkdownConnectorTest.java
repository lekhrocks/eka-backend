package com.eka.test.unit.ingestion;

import com.eka.common.domain.model.Source;
import com.eka.ingestion.infrastructure.connector.MarkdownConnector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownConnectorTest {

    private final MarkdownConnector connector = new MarkdownConnector();

    @Test
    void supportedTypeShouldReturnMarkdown() {
        assertEquals("MARKDOWN", connector.supportedType());
    }

    @Test
    void fetchWithNullUrlShouldReturnEmptyList() {
        var source = Source.builder().build();
        source.setUrl(null);

        var result = connector.fetch(source);
        assertTrue(result.isEmpty());
    }

    @Test
    void fetchWithMissingFileShouldReturnEmptyList() {
        var source = Source.builder().build();
        source.setUrl("/nonexistent/file.md");

        var result = connector.fetch(source);
        assertTrue(result.isEmpty());
    }
}
