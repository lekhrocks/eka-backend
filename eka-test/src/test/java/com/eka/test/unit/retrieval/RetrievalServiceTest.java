package com.eka.test.unit.retrieval;

import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.GraphContextPort;
import com.eka.common.domain.port.RerankingPort;
import com.eka.retrieval.application.service.MetadataFilterBuilder;
import com.eka.retrieval.application.service.RetrievalService;
import com.eka.retrieval.infrastructure.persistence.FtsSearchRepository;
import com.eka.retrieval.infrastructure.persistence.VectorSearchRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RetrievalServiceTest {

    @Mock private EmbeddingPort embeddingService;
    @Mock private VectorSearchRepository vectorSearchRepository;
    @Mock private FtsSearchRepository ftsSearchRepository;
    @Mock private RerankingPort rerankingPort;

    private RetrievalService service;

    @BeforeEach
    void setUp() {
        service = new RetrievalService(embeddingService, vectorSearchRepository,
                ftsSearchRepository, Optional.of(rerankingPort), Optional.empty());
    }

    @Test
    void retrieveShouldReturnSemanticResults() {
        when(embeddingService.embed("test query")).thenReturn(Mono.just(new float[]{1.0f, 2.0f}));
        when(vectorSearchRepository.findTopK(anyString(), eq(5)))
                .thenReturn(List.of(
                        DocumentChunk.builder().id(UUID.randomUUID()).content("result1").build()
                ));

        var results = service.retrieve("test query", 5).block();
        assertFalse(results.isEmpty());
        assertEquals("result1", results.get(0).content());
    }

    @Test
    void retrieveWithEmptyResultsShouldReturnEmpty() {
        when(embeddingService.embed("query")).thenReturn(Mono.just(new float[]{1.0f}));
        when(vectorSearchRepository.findTopK(anyString(), eq(5)))
                .thenReturn(List.of());

        var results = service.retrieve("query", 5).block();
        assertTrue(results.isEmpty());
    }

    @Test
    void retrieveHybridShouldMergeSemanticAndFts() {
        when(embeddingService.embed(anyString())).thenReturn(Mono.just(new float[]{1.0f, 2.0f}));
        when(vectorSearchRepository.findTopK(anyString(), eq(16)))
                .thenReturn(List.of(
                        DocumentChunk.builder().id(UUID.randomUUID()).content("semantic").build()
                ));
        when(ftsSearchRepository.findTopKByFts(anyString(), eq(16)))
                .thenReturn(List.of());
        when(rerankingPort.rerank(anyString(), any(), eq(8)))
                .thenReturn(List.of());

        var results = service.retrieveHybrid("test", 8).block();
        assertNotNull(results);
    }

    @Test
    void retrieveHybridWithFiltersShouldUseFilteredQueries() {
        var filters = new MetadataFilterBuilder.Builder()
                .repository("my-repo")
                .language("java")
                .build();

        when(embeddingService.embed(anyString())).thenReturn(Mono.just(new float[]{1.0f}));
        when(vectorSearchRepository.findTopKFiltered(anyString(), eq(16), eq("my-repo"), eq("java"), isNull(), isNull(), isNull()))
                .thenReturn(List.of());
        when(ftsSearchRepository.findTopKByFtsFiltered(anyString(), eq(16), eq("my-repo"), eq("java"), isNull(), isNull(), isNull()))
                .thenReturn(List.of());
        when(rerankingPort.rerank(anyString(), any(), eq(8)))
                .thenReturn(List.of());

        var results = service.retrieveHybrid("query", 8, filters).block();
        assertNotNull(results);
    }
}
