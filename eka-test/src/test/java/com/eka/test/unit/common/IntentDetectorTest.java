package com.eka.test.unit.common;

import com.eka.chat.application.service.IntentDetector;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntentDetectorTest {

    @Test void detectLogQueryShouldReturnLogAnalysis() {
        var detector = new IntentDetector(null);
        // Uses pattern matching which doesn't need LlmPort
        assertEquals(com.eka.common.domain.enums.Intent.LOG_ANALYSIS,
            detector.detect("NPE at InvoiceService.java:42"));
        assertEquals(com.eka.common.domain.enums.Intent.LOG_ANALYSIS,
            detector.detect("stack trace: java.lang.NullPointerException"));
    }

    @Test void detectApiQuery() {
        var detector = new IntentDetector(null);
        assertEquals(com.eka.common.domain.enums.Intent.API_QUERY,
            detector.detect("how to call GET /api/v1/chat"));
    }

    @Test void detectCodeQuery() {
        var detector = new IntentDetector(null);
        assertEquals(com.eka.common.domain.enums.Intent.CODE_QUERY,
            detector.detect("implement a function that sorts an array"));
    }

    @Test void detectArchitectureQuery() {
        var detector = new IntentDetector(null);
        assertEquals(com.eka.common.domain.enums.Intent.ARCHITECTURE_QUERY,
            detector.detect("system architecture for payment service"));
    }

    @Test void detectDocQueryShouldReturnDocumentQa() {
        var detector = new IntentDetector(null);
        assertEquals(com.eka.common.domain.enums.Intent.DOCUMENT_QA,
            detector.detect("what is this document about"));
    }
}
