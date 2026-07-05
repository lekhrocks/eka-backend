package com.eka.chat.application.service;

import com.eka.common.domain.port.LlmPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiFeatureService {

    private final LlmPort llmPort;
    private static final Map<String, String> SYSTEM_PROMPTS = Map.ofEntries(
        Map.entry("architecture",
            "You are a solutions architect. Explain the design and include Mermaid.js diagrams "
            + "as ```mermaid ... ``` blocks. Be concise and technical."),
        Map.entry("sequence-diagram",
            "You are a solutions architect. Generate a Mermaid.js sequence diagram that shows "
            + "the flow described. Return ONLY the ```mermaid sequenceDiagram ... ``` block, "
            + "with no extra prose."),
        Map.entry("log-analysis",
            "You are a production engineer. Analyze the logs or stack trace. "
            + "Provide: Root Cause, Impact, Suggested Fix."),
        Map.entry("generate-tests",
            "You are a QA engineer. Generate runnable unit tests for the given code. "
            + "Use the testing framework implied by the context."),
        Map.entry("generate-client",
            "You are an SDK developer. Generate a typed client from the API specification. "
            + "Include request/response types and example usage."),
        Map.entry("review-pr",
            "You are a senior code reviewer. Review the pull request diff. "
            + "Provide: Summary, Issues (with severity), Suggestions."),
        Map.entry("compare-apis",
            "You are an API compatibility analyst. Compare the two API specifications. "
            + "List: Breaking Changes, Additions, Removals."),
        Map.entry("explain-api",
            "You are an API documentation expert. Given an API endpoint or OpenAPI spec fragment, "
            + "explain its purpose, parameters, request/response schemas, error codes, and "
            + "provide a concrete usage example. Be precise and developer-friendly."),
        Map.entry("generate-postman",
            "You are a developer tools engineer. Generate a valid Postman Collection v2.1 JSON "
            + "for the given API specification. Include example request bodies and headers. "
            + "Return only valid JSON, no prose."),
        Map.entry("summarize-repo",
            "You are a senior engineer. Given a summary of a repository's key files and structure, "
            + "provide: (1) What the service does, (2) Key components and their roles, "
            + "(3) Data flows, (4) External dependencies, (5) Notable patterns or concerns.")
    );

    public Flux<String> generateArchitecture(String prompt) {
        return call("architecture", prompt);
    }

    public Flux<String> generateSequenceDiagram(String prompt) {
        return call("sequence-diagram", prompt);
    }

    public Flux<String> explainApi(String spec, Map<String, String> ctx) {
        String endpoint = ctx != null ? ctx.getOrDefault("endpoint", "") : "";
        String prompt = endpoint.isBlank()
                ? "API Spec:\n" + spec
                : "Endpoint: " + endpoint + "\n\nSpec:\n" + spec;
        return call("explain-api", prompt);
    }

    public Flux<String> generatePostman(String spec, Map<String, String> ctx) {
        String baseUrl = ctx != null ? ctx.getOrDefault("baseUrl", "https://api.example.com") : "https://api.example.com";
        String prompt = "Base URL: " + baseUrl + "\n\nAPI Spec:\n" + spec;
        return call("generate-postman", prompt);
    }

    public Flux<String> summarizeRepo(String prompt, Map<String, String> ctx) {
        String repoName = ctx != null ? ctx.getOrDefault("repository", "unknown") : "unknown";
        String fullPrompt = "Repository: " + repoName + "\n\n" + prompt;
        return call("summarize-repo", fullPrompt);
    }

    public Flux<String> analyzeLogs(String logs, Map<String, String> ctx) {
        String prompt = "Logs:\n" + logs + "\n\nContext:\n" + (ctx != null ? ctx : Map.of());
        return call("log-analysis", prompt);
    }

    public Flux<String> generateTests(String code, Map<String, String> ctx) {
        String prompt = "Code:\n" + code + "\n\nContext:\n" + (ctx != null ? ctx : Map.of());
        return call("generate-tests", prompt);
    }

    public Flux<String> generateClient(String spec, Map<String, String> ctx) {
        String prompt = "API Spec:\n" + spec + "\n\nLanguage:\n" + (ctx != null ? ctx.get("language") : "java");
        return call("generate-client", prompt);
    }

    public Flux<String> reviewPr(String title, Map<String, String> ctx) {
        String diff = ctx != null ? ctx.getOrDefault("diff", "") : "";
        String prompt = "Title: " + title + "\n\nDiff:\n" + diff;
        return call("review-pr", prompt);
    }

    public Flux<String> compareApis(String specA, String specB) {
        String prompt = "Spec A:\n" + specA + "\n\nSpec B:\n" + specB;
        return call("compare-apis", prompt);
    }

    /** Single-prompt overload for controllers that provide one combined string. */
    public Flux<String> compareApis(String prompt) {
        return call("compare-apis", prompt);
    }

    private Flux<String> call(String feature, String userMessage) {
        String system = SYSTEM_PROMPTS.getOrDefault(feature, "");
        return llmPort.stream(system, userMessage);
    }
}
