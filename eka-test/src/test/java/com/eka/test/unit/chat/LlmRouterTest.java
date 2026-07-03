package com.eka.test.unit.chat;

import com.eka.chat.application.service.LlmRouter;
import com.eka.common.domain.enums.Intent;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LlmRouterTest {

    @Test
    void defaultProviderShouldBeAnthropic() {
        var router = new LlmRouter("anthropic", Map.of());
        assertEquals("anthropic", router.selectProvider(Intent.CODE_QUERY, 100));
    }

    @Test
    void overrideShouldTakePrecedence() {
        var router = new LlmRouter("anthropic", Map.of("CODE_QUERY", "openai"));
        assertEquals("openai", router.selectProvider(Intent.CODE_QUERY, 100));
    }

    @Test
    void generalWithLowComplexityShouldReturnOpenai() {
        var router = new LlmRouter("anthropic", Map.of());
        assertEquals("openai", router.selectProvider(Intent.GENERAL, 50));
    }

    @Test
    void generalWithHighComplexityShouldReturnDefault() {
        var router = new LlmRouter("anthropic", Map.of());
        assertEquals("anthropic", router.selectProvider(Intent.GENERAL, 500));
    }
}
