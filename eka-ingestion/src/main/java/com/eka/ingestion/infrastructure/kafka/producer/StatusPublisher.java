package com.eka.ingestion.infrastructure.kafka.producer;

import com.eka.common.application.dto.IngestionStatusEvent;
import com.eka.common.domain.enums.IngestionStatus;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class StatusPublisher {

    private final KafkaTemplate<String, IngestionStatusEvent> kafkaTemplate;

    @Value("${eka.kafka.topics.ingestion-status}")
    private String topic;

    public void publish(UUID sourceId, UUID documentId,
                        IngestionStatus status, int totalChunks,
                        int processedChunks, String errorMessage) {
        var event = new IngestionStatusEvent(
                sourceId, documentId, status.name(),
                totalChunks, processedChunks, errorMessage
        );
        kafkaTemplate.send(topic, sourceId.toString(), event)
                .whenComplete((result, ex) -> {
                    if (ex != null) log.error("Failed to publish status event", ex);
                });
    }
}
