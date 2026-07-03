package com.eka.ingestion.infrastructure.kafka.dlq;

import com.eka.common.application.dto.IngestionRequestEvent;
import com.eka.common.domain.model.FailedJob;
import com.eka.ingestion.infrastructure.persistence.FailedJobRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class DlqConsumer {

    private final FailedJobRepository failedJobRepository;
    private final ObjectMapper objectMapper;

    @KafkaListener(
            topics = "${eka.kafka.topics.ingestion-dlq}",
            groupId = "eka-dlq-monitor"
    )
    public void consume(ConsumerRecord<String, IngestionRequestEvent> record) {
        log.error("DLQ event received: sourceId={}", record.key());
        try {
            failedJobRepository.save(FailedJob.builder()
                    .sourceId(UUID.fromString(record.key()))
                    .eventJson(toJson(record.value()))
                    .error("kafka-dlq")
                    .retryCount(0)
                    .build());
        } catch (Exception e) {
            log.error("Failed to persist DLQ event", e);
        }
    }

    private String toJson(IngestionRequestEvent event) {
        try { return objectMapper.writeValueAsString(event); }
        catch (JsonProcessingException e) { return "{}"; }
    }
}
