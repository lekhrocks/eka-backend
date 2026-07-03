package com.eka.test.unit.ingestion;

import com.eka.common.domain.enums.SourceType;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.infrastructure.connector.PdfConnector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PdfConnectorTest {

    @Test void returnsEmptyForNullUrl() {
        assertTrue(new PdfConnector().fetch(Source.builder().type(SourceType.PDF).build()).isEmpty());
    }

    @Test void returnsEmptyForMissingFile() {
        assertTrue(new PdfConnector().fetch(
            Source.builder().type(SourceType.PDF).url("/nonexistent/file.pdf").build()).isEmpty());
    }

    @Test void supportedTypeIsPdf() { assertEquals("PDF", new PdfConnector().supportedType()); }
}
