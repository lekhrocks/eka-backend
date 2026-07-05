package com.eka.chat.infrastructure.ai;

import com.eka.common.domain.port.LlmPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.anthropic.AnthropicChatModel;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.ollama.OllamaChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Production LLM adapter — implements LlmPort via Spring AI ChatClient.
 *
 * Each provider bean is injected with {@code required = false} so the
 * application starts successfully even when only one provider's
 * auto-configuration is active (i.e. only one API key is supplied).
 * The active provider is resolved at call time; falls back to whichever
 * client was wired if the requested one is not available.
 *
 * Skipped entirely in test context because MockLlmAdapter is @Primary there
 * (honoured via @ConditionalOnMissingBean).
 */
@Slf4j
@Component
@ConditionalOnMissingBean(LlmPort.class)
public class LlmAdapter implements LlmPort {

    private final String defaultProvider;
    private final Map<String, ChatClient> clients = new HashMap<>();
    private ChatClient fallbackClient;

    @Autowired
    public LlmAdapter(
            @Value("${eka.llm.active-provider:anthropic}") String defaultProvider,
            ChatClient.Builder defaultBuilder,
                      @Autowired(required = false) Optional<OpenAiChatModel> openAiModel,
                      @Autowired(required = false) Optional<AnthropicChatModel> anthropicModel,
                      @Autowired(required = false) Optional<OllamaChatModel> ollamaModel) {

        this.defaultProvider = defaultProvider;

        openAiModel.ifPresent(m -> {
            clients.put("openai", ChatClient.builder(m).build());
            log.info("LlmAdapter: OpenAI provider wired");
        });
        anthropicModel.ifPresent(m -> {
            clients.put("anthropic", ChatClient.builder(m).build());
            log.info("LlmAdapter: Anthropic provider wired");
        });
        ollamaModel.ifPresent(m -> {
            clients.put("ollama", ChatClient.builder(m).build());
            log.info("LlmAdapter: Ollama provider wired");
        });

        // The default ChatClient.Builder is always available (Spring AI core).
        // Use it as the ultimate fallback so stream() never NPEs.
        this.fallbackClient = defaultBuilder.build();

        if (clients.isEmpty()) {
            log.warn("LlmAdapter: no provider-specific models were wired — "
                    + "all calls will use the default ChatClient builder");
        }
    }

    @Override
    public Flux<String> stream(String systemPrompt, String userMessage) {
        return stream(systemPrompt, userMessage, defaultProvider);
    }

    @Override
    public Flux<String> stream(String systemPrompt, String userMessage, String provider) {
        ChatClient client = clients.getOrDefault(provider, fallbackClient);
        if (!clients.containsKey(provider)) {
            log.warn("LlmAdapter: requested provider '{}' is not wired; using fallback", provider);
        }
        return client.prompt()
                .system(systemPrompt)
                .user(userMessage)
                .stream()
                .content();
    }
}
