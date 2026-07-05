package com.eka.test.unit.common;

import com.eka.chat.application.service.IntentDetector;
import com.eka.common.domain.enums.Intent;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class IntentDetectorTest {

    @Test void detectLogQueryShouldReturnLogAnalysis() {
        var detector = new IntentDetector(null);
        // Uses pattern matching which doesn't need LlmPort
        assertEquals(Intent.LOG_ANALYSIS,
            detector.detect("NPE at InvoiceService.java:42").block());
        assertEquals(Intent.LOG_ANALYSIS,
            detector.detect("stack trace: java.lang.NullPointerException").block());
    }

    @Test void detectApiQuery() {
        var detector = new IntentDetector(null);
        assertEquals(Intent.API_QUERY,
            detector.detect("how to call GET /api/v1/chat").block());
    }

    @Test void detectCodeQuery() {
        var detector = new IntentDetector(null);
        assertEquals(Intent.CODE_QUERY,
            detector.detect("implement a function that sorts an array").block());
    }

    @Test void detectArchitectureQuery() {
        var detector = new IntentDetector(null);
        assertEquals(Intent.ARCHITECTURE_QUERY,
            detector.detect("system architecture for payment service").block());
    }

    @Test void detectDocQueryShouldReturnDocumentQa() {
        var detector = new IntentDetector(null);
        assertEquals(Intent.DOCUMENT_QA,
            detector.detect("what is this document about").block());
    }
}
