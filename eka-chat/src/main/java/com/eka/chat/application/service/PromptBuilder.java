package com.eka.chat.application.service;

import com.eka.common.domain.enums.Intent;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class PromptBuilder {

    // ponytail: hardcoded fallbacks. Primary source is prompt_templates DB table.
    private static final Map<Intent, String> SYSTEM_PROMPTS = Map.of(
            Intent.CODE_QUERY,
            "You are an expert software engineer. Explain code clearly, cite file paths and classes. If unsure, admit it.",
            Intent.API_QUERY,
            "You are an API documentation expert. Include endpoint paths, HTTP methods, request/response schemas, and examples.",
            Intent.ARCHITECTURE_QUERY,
            "You are a solutions architect. Explain the design and offer Mermaid diagrams where helpful.",
            Intent.LOG_ANALYSIS,
            "You are a production engineer. Identify root cause and suggest fixes. Reference source files when possible.",
            Intent.DOCUMENT_QA,
            "You are a technical writer. Answer based strictly on the provided excerpts. Cite document and section for each claim.",
            Intent.GENERAL,
            "You are an engineering assistant. Answer based on the provided context. If unsure, say so."
    );

    private final PromptTemplateService promptTemplateService;

    public PromptBuilder(PromptTemplateService promptTemplateService) {
        this.promptTemplateService = promptTemplateService;
    }

    public String buildSystem(Intent intent) {
        String name = intent.name().toLowerCase();
        return promptTemplateService.getTemplate(name)
                .orElseGet(() -> SYSTEM_PROMPTS.getOrDefault(intent, SYSTEM_PROMPTS.get(Intent.GENERAL)));
    }
}
