package com.eka.web.admin;

import com.eka.common.application.dto.IngestionStatusDto;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.publisher.Sinks;

@Configuration
public class IngestionStatusSinkConfig {

    @Bean
    public Sinks.Many<IngestionStatusDto> ingestionStatusSink() {
        return Sinks.many().multicast().onBackpressureBuffer();
    }
}
