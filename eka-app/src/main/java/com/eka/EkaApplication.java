package com.eka;

import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.LlmPort;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Flux;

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
        return text -> new float[1536];
    }
}
