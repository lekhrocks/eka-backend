package com.eka.web.admin;

import com.eka.auth.infrastructure.persistence.UserRepository;
import com.eka.common.application.dto.IngestionStatusDto;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.model.Source;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.ingestion.infrastructure.kafka.producer.IngestionPublisher;
import com.eka.ingestion.infrastructure.persistence.SourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import jakarta.persistence.EntityManager;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/sources")
@RequiredArgsConstructor
public class SourceController {

    private final SourceRepository sourceRepository;
    private final IngestionPublisher ingestionPublisher;
    private final Sinks.Many<IngestionStatusDto> statusSink;
    private final UserRepository userRepository;
    private final EmbeddingPort embeddingService;
    private final EntityManager entityManager;

    @PostMapping
    public Mono<Source> create(@RequestBody Source source, java.security.Principal principal) {
        return Mono.fromCallable(() -> {
            if (principal != null) {
                userRepository.findById(UUID.fromString(principal.getName()))
                        .ifPresent(user -> {
                            source.setOwnerId(user.getId());
                        });
            }
            return sourceRepository.save(source);
        });
    }

    @GetMapping
    public Flux<Source> list(java.security.Principal principal) {
        return Flux.fromIterable(sourceRepository.findAll());
    }

    @PostMapping("/{id}/sync")
    public Mono<Void> sync(@PathVariable UUID id) {
        return Mono.fromRunnable(() -> {
            Source source = sourceRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Source not found: " + id));
            ingestionPublisher.publish(source, "admin");
        });
    }

    /** Re-embed all existing chunks for a source without re-fetching. Used after embedding model upgrade. */
    @PostMapping("/{id}/re-embed")
    public Mono<String> reEmbed(@PathVariable UUID id) {
        return Mono.fromCallable(() -> {
            @SuppressWarnings("unchecked")
            List<DocumentChunk> chunks = entityManager.createNativeQuery(
                    "SELECT * FROM document_chunks WHERE document_id IN "
                    + "(SELECT id FROM documents WHERE source_id = :sourceId)", DocumentChunk.class)
                    .setParameter("sourceId", id)
                    .getResultList();
            if (chunks.isEmpty()) return "No chunks to re-embed";
            List<String> contents = chunks.stream().map(DocumentChunk::getContent).toList();
            List<float[]> vectors = embeddingService.embedAll(contents).block();
            if (vectors == null) return "Embedding failed";
            for (int i = 0; i < chunks.size(); i++) {
                chunks.get(i).setEmbedding(vectors.get(i));
                entityManager.merge(chunks.get(i));
            }
            return "Re-embedded " + chunks.size() + " chunks";
        });
    }

    @DeleteMapping("/{id}")
    public Mono<Void> delete(@PathVariable UUID id) {
        return Mono.fromRunnable(() -> sourceRepository.deleteById(id));
    }

    @GetMapping(value = "/{id}/status/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<IngestionStatusDto> streamStatus(@PathVariable UUID id) {
        return statusSink.asFlux()
                .filter(e -> e.sourceId().equals(id));
    }
}
