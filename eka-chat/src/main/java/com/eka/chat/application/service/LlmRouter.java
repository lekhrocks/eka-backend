package com.eka.chat.application.service;

import com.eka.common.domain.enums.Intent;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class LlmRouter {

    private final String defaultProvider;
    private final Map<String, String> overrides;
    private final Map<String, String> userOverrides;

    public LlmRouter(
            @Value("${eka.llm.routing.default:anthropic}") String defaultProvider,
            @Value("#{${eka.llm.routing.overrides:{:}}}") Map<String, String> overrides,
            @Value("#{${eka.llm.user-overrides:{:}}}") Map<String, String> userOverrides) {
        this.defaultProvider = defaultProvider;
        this.overrides = overrides;
        this.userOverrides = userOverrides;
    }

    public String selectProvider(Intent intent) {
        return overrides.getOrDefault(intent.name(), defaultProvider);
    }

    public String selectProvider(Intent intent, String userId) {
        if (userId != null && userOverrides.containsKey(userId)) {
            return userOverrides.get(userId);
        }
        return selectProvider(intent);
    }
}
