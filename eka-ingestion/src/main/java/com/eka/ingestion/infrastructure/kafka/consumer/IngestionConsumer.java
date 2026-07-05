package com.eka.ingestion.infrastructure.kafka.consumer;

import com.eka.common.application.dto.IngestionRequestEvent;
import com.eka.common.domain.enums.IngestionStatus;
import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.model.Source;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.GraphContextPort;
import com.eka.ingestion.application.service.ChunkingService;
import com.eka.ingestion.application.service.MetadataEnricher;
import com.eka.ingestion.infrastructure.connector.ConnectorFactory;
import com.eka.ingestion.infrastructure.kafka.producer.StatusPublisher;
import com.eka.ingestion.infrastructure.persistence.DocumentRepository;
import com.eka.ingestion.infrastructure.persistence.SourceRepository;
import com.eka.ingestion.infrastructure.persistence.VectorStoreWriter;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class IngestionConsumer {

    private final ConnectorFactory   connectorFactory;
    private final ChunkingService    chunkingService;
    private final MetadataEnricher   metadataEnricher;
    private final EmbeddingPort      embeddingService;
    private final VectorStoreWriter  vectorStoreWriter;
    private final StatusPublisher    statusPublisher;
    private final DocumentRepository documentRepository;
    private final SourceRepository   sourceRepository;
    private final EntityManager      entityManager;
    private final GraphContextPort   graphContextPort;

    /**
     * Kafka listener for ingestion requests.
     * @Transactional is NOT on this method — transaction boundary is per-document
     * so a failure on doc N does not roll back successfully persisted docs 1…N-1.
     */
    @KafkaListener(
            topics      = "${eka.kafka.topics.ingestion-requests}",
            groupId     = "eka-ingestion",
            concurrency = "3"
    )
    public void consume(IngestionRequestEvent event, Acknowledgment ack) {
        MDC.put("sourceId", event.sourceId().toString());
        log.info("Processing ingestion for sourceId={}", event.sourceId());

        try {
            Source source = sourceRepository.findById(event.sourceId())
                    .orElseThrow(() -> new IllegalArgumentException(
                            "Source not found: " + event.sourceId()));

            var connector = connectorFactory.get(source);
            List<Document> rawDocs = connector.fetch(source);

            for (Document doc : rawDocs) {
                processDocument(event, source, doc);
            }

            ack.acknowledge();
        } finally {
            MDC.remove("sourceId");
            MDC.remove("kafkaOffset");
        }
    }

    /**
     * Processes and persists a single document in its own transaction.
     * Re-throws the original exception (not wrapped) so DefaultErrorHandler
     * exception-type policies and DLQ routing work correctly.
     */
    @Transactional
    protected void processDocument(IngestionRequestEvent event, Source source, Document doc) {
        MDC.put("docId", doc.getId() != null ? doc.getId().toString() : "null");
        try {
            // Resolve team name from source_teams for multi-tenant isolation
            String teamName = null;
            var teamResult = entityManager.createNativeQuery(
                    "SELECT team_name FROM source_teams WHERE source_id = :sourceId LIMIT 1")
                    .setParameter("sourceId", source.getId())
                    .getResultList();
            if (!teamResult.isEmpty()) teamName = (String) teamResult.get(0);
            doc.setTeamName(teamName);

            statusPublisher.publish(event.sourceId(), doc.getId(),
                    IngestionStatus.PROCESSING, 0, 0, null);

            var chunks   = chunkingService.chunk(doc);
            var enriched = metadataEnricher.enrich(chunks, doc);

            // Batch embed all chunks in one call instead of per-chunk HTTP round-trips
            List<String> contents = enriched.stream().map(DocumentChunk::getContent).toList();
            List<float[]> vectors = embeddingService.embedAll(contents).block();
            for (int i = 0; i < enriched.size(); i++) {
                enriched.get(i).setEmbedding(vectors.get(i));
            }

            vectorStoreWriter.upsert(enriched);

            // Store graph entities for each chunk
            for (var chunk : enriched) {
                graphContextPort.storeEntities(
                        chunk.getId().toString(),
                        chunk.getContent(),
                        chunk.getFilePath(),
                        chunk.getRepository());
            }

            documentRepository.markDone(doc.getId());

            statusPublisher.publish(event.sourceId(), doc.getId(),
                    IngestionStatus.DONE, enriched.size(), enriched.size(), null);

        } catch (Exception ex) {
            log.error("Ingestion failed for sourceId={} docId={}",
                    event.sourceId(), doc.getId(), ex);
            statusPublisher.publish(event.sourceId(), doc.getId(),
                    IngestionStatus.FAILED, 0, 0, ex.getMessage());
            throw ex;
        } finally {
            MDC.remove("docId");
        }
    }
}
