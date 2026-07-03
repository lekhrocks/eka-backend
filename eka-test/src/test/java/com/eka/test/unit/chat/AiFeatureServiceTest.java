package com.eka.test.unit.chat;

import com.eka.chat.application.service.AiFeatureService;
import com.eka.common.domain.port.LlmPort;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;

import static org.junit.jupiter.api.Assertions.assertTrue;

class AiFeatureServiceTest {

    @Test
    void generateArchitectureReturnsMermaid() {
        LlmPort llm = (s, u) -> Flux.just("```mermaid\ngraph TD; A-->B\n```");
        var service = new AiFeatureService(llm);
        String result = service.generateArchitecture("describe payment flow");
        assertTrue(result.contains("mermaid"));
    }

    @Test
    void analyzeLogsReturnsAnalysis() {
        LlmPort llm = (s, u) -> Flux.just("Root Cause: NullPointerException in InvoiceService");
        var service = new AiFeatureService(llm);
        String result = service.analyzeLogs("NPE at line 42", null);
        assertTrue(result.contains("Root Cause"));
    }

    @Test
    void generateTestsReturnsCode() {
        LlmPort llm = (s, u) -> Flux.just("@Test\nvoid shouldCalculate() {}");
        var service = new AiFeatureService(llm);
        String result = service.generateTests("public int add(int a, int b) { return a+b; }", null);
        assertTrue(result.contains("@Test"));
    }

    @Test
    void reviewPrReturnsReview() {
        LlmPort llm = (s, u) -> Flux.just("Issues: None found");
        var service = new AiFeatureService(llm);
        String result = service.reviewPr("Fix bug in payment", java.util.Map.of("diff", "-old +new"));
        assertTrue(result.contains("Issues"));
    }

    @Test
    void compareApisReturnsComparison() {
        LlmPort llm = (s, u) -> Flux.just("Breaking Changes: 2");
        var service = new AiFeatureService(llm);
        String result = service.compareApis("spec A content", "spec B content");
        assertTrue(result.contains("Breaking"));
    }
}
