package com.eka.test.unit.chat;

import com.eka.chat.application.service.LlmRouter;
import com.eka.common.domain.enums.Intent;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LlmRouterTest {

    @Test
    void defaultProviderShouldBeReturnedWhenNoOverrides() {
        var router = new LlmRouter("anthropic", Map.of(), Map.of());
        assertEquals("anthropic", router.selectProvider(Intent.CODE_QUERY));
    }

    @Test
    void overrideShouldTakePrecedence() {
        var router = new LlmRouter("anthropic", Map.of("CODE_QUERY", "openai"), Map.of());
        assertEquals("openai", router.selectProvider(Intent.CODE_QUERY));
    }

    @Test
    void generalWithNoOverrideUsesDefault() {
        var router = new LlmRouter("anthropic", Map.of(), Map.of());
        assertEquals("anthropic", router.selectProvider(Intent.GENERAL));
    }

    @Test
    void userOverrideShouldTakePrecedence() {
        var router = new LlmRouter("anthropic", Map.of(), Map.of("user1", "openai"));
        assertEquals("openai", router.selectProvider(Intent.GENERAL, "user1"));
    }

    @Test
    void unknownUserGetsDefault() {
        var router = new LlmRouter("anthropic", Map.of(), Map.of());
        assertEquals("anthropic", router.selectProvider(Intent.GENERAL, "unknown"));
    }
}
