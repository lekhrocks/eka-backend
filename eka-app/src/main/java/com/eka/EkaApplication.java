package com.eka;

import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.GraphContextPort;
import com.eka.common.domain.port.LlmPort;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@SpringBootApplication
public class EkaApplication {

    public static void main(String[] args) {
        SpringApplication.run(EkaApplication.class, args);
    }

    @Bean
    @ConditionalOnMissingBean(LlmPort.class)
    LlmPort mockLlmPort() {
        return (system, user) -> Flux.just("[mock]");
    }

    @Bean
    @ConditionalOnMissingBean(EmbeddingPort.class)
    EmbeddingPort mockEmbeddingPort() {
        // ponytail: only used when no embedding module is on the classpath — error so callers degrade to FTS
        return text -> Mono.error(new IllegalStateException("No embedding provider configured"));
    }

    @Bean
    @ConditionalOnMissingBean(GraphContextPort.class)
    GraphContextPort noopGraphPort() {
        return new GraphContextPort() {
            @Override public void storeEntities(String chunkId, String content, String filePath, String repository) {}
            @Override public Map<String, List<String>> findRelated(String query, int limit) { return Map.of(); }
            @Override public List<String> findRelatedEntities(String filePath, int limit) { return List.of(); }
        };
    }
}
