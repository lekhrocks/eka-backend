package com.eka.ingestion.infrastructure.kafka.producer;

import com.eka.common.application.dto.IngestionRequestEvent;
import com.eka.common.domain.model.Source;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
@Slf4j
public class IngestionPublisher {

    private final KafkaTemplate<String, IngestionRequestEvent> kafkaTemplate;

    @Value("${eka.kafka.topics.ingestion-requests}")
    private String topic;

    public void publish(Source source, String triggeredBy) {
        var event = new IngestionRequestEvent(
                source.getId(), source.getType().name(),
                triggeredBy, Instant.now()
        );
        kafkaTemplate.send(topic, source.getId().toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) log.error("Failed to publish ingestion event", ex);
                });
    }
}
