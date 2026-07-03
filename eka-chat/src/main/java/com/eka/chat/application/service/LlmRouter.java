package com.eka.chat.application.service;

import com.eka.common.domain.enums.Intent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class LlmRouter {

    private final String defaultProvider;
    private final Map<String, String> overrides;

    public LlmRouter(
            @Value("${eka.llm.routing.default:anthropic}") String defaultProvider,
            @Value("#{${eka.llm.routing.overrides:{:}}}") Map<String, String> overrides) {
        this.defaultProvider = defaultProvider;
        this.overrides = overrides;
    }

    public String selectProvider(Intent intent, int estimatedComplexity) {
        if (overrides.containsKey(intent.name())) {
            return overrides.get(intent.name());
        }
        if (intent == Intent.GENERAL && estimatedComplexity < 200) {
            return "openai";
        }
        return defaultProvider;
    }
}
