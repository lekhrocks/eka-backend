package com.eka.test.unit.chat;

import com.eka.chat.application.service.PromptBuilder;
import com.eka.chat.application.service.PromptTemplateService;
import com.eka.common.domain.enums.Intent;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PromptBuilderTest {

    @Test
    void buildSystemReturnsDefaultForCodeQuery() {
        var tplService = new PromptTemplateService(null, null) {
            public java.util.Optional<String> getTemplate(String name) { return Optional.empty(); }
        };
        var builder = new PromptBuilder(tplService);
        assertTrue(builder.buildSystem(Intent.CODE_QUERY).contains("software engineer"));
    }

    @Test
    void buildSystemReturnsApiPrompt() {
        var tplService = new PromptTemplateService(null, null) {
            public java.util.Optional<String> getTemplate(String name) { return Optional.empty(); }
        };
        var builder = new PromptBuilder(tplService);
        assertTrue(builder.buildSystem(Intent.API_QUERY).contains("API documentation"));
    }
}
