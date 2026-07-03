package com.eka.ingestion.infrastructure.kafka.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.common.config.TopicConfig;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaConfig {

    @Value("${eka.kafka.topics.ingestion-requests}")
    private String requestsTopic;

    @Value("${eka.kafka.topics.ingestion-status}")
    private String statusTopic;

    @Value("${eka.kafka.topics.ingestion-dlq}")
    private String dlqTopic;

    @Bean
    public NewTopic ingestionRequestsTopic() {
        return TopicBuilder.name(requestsTopic)
                .partitions(6)
                .replicas(1)
                .config(TopicConfig.RETENTION_MS_CONFIG, "604800000")
                .build();
    }

    @Bean
    public NewTopic ingestionStatusTopic() {
        return TopicBuilder.name(statusTopic)
                .partitions(1)
                .replicas(1)
                .build();
    }

    @Bean
    public NewTopic ingestionDlqTopic() {
        return TopicBuilder.name(dlqTopic)
                .partitions(1)
                .replicas(1)
                .build();
    }
}
