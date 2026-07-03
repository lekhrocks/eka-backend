package com.eka.web.admin;

import com.eka.common.application.dto.IngestionStatusDto;
import com.eka.common.application.dto.IngestionStatusEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Sinks;

@Component
@RequiredArgsConstructor
@Slf4j
public class IngestionStatusConsumer {

    private final Sinks.Many<IngestionStatusDto> statusSink;

    @KafkaListener(topics = "eka.ingestion.status", groupId = "eka-status-bridge")
    public void consume(IngestionStatusEvent event) {
        log.info("Received ingestion status event for document {}: {}", event.documentId(), event.status());
        var dto = new IngestionStatusDto(
                event.sourceId(),
                event.documentId(),
                event.status(),
                event.totalChunks(),
                event.processedChunks(),
                event.errorMessage()
        );
        statusSink.tryEmitNext(dto);
    }
}
