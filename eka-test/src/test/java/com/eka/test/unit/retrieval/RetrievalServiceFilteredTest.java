package com.eka.test.unit.retrieval;

import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.GraphContextPort;
import com.eka.retrieval.application.service.MetadataFilterBuilder;
import com.eka.retrieval.application.service.RetrievalService;
import com.eka.retrieval.infrastructure.persistence.FtsSearchRepository;
import com.eka.retrieval.infrastructure.persistence.VectorSearchRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RetrievalServiceFilteredTest {

    @Mock EmbeddingPort embeddingService;
    @Mock VectorSearchRepository vectorRepo;
    @Mock FtsSearchRepository ftsRepo;

    @Test void filteredSearchWithRepositoryFilter() {
        when(embeddingService.embed(anyString())).thenReturn(Mono.just(new float[1536]));
        var chunk = new DocumentChunk(); chunk.setId(UUID.randomUUID()); chunk.setContent("content"); chunk.setRepository("myrepo");
        when(vectorRepo.findTopKFiltered(anyString(), anyInt(), eq("myrepo"), isNull(), isNull(), isNull(), isNull())).thenReturn(List.of(chunk));
        when(ftsRepo.findTopKByFtsFiltered(anyString(), anyInt(), eq("myrepo"), isNull(), isNull(), isNull(), isNull())).thenReturn(List.of());
        var svc = new RetrievalService(embeddingService, vectorRepo, ftsRepo, Optional.empty(), Optional.empty());
        var filters = new MetadataFilterBuilder.Builder().repository("myrepo").build();
        assertFalse(svc.retrieveHybrid("test", 5, filters).block().isEmpty());
    }

    @Test void filteredSearchWithRepoAndLanguage() {
        when(embeddingService.embed(anyString())).thenReturn(Mono.just(new float[1536]));
        var chunk = new DocumentChunk(); chunk.setId(UUID.randomUUID()); chunk.setContent("content"); chunk.setRepository("myrepo"); chunk.setLanguage("java");
        when(vectorRepo.findTopKFiltered(anyString(), anyInt(), eq("myrepo"), eq("java"), isNull(), isNull(), isNull())).thenReturn(List.of(chunk));
        when(ftsRepo.findTopKByFtsFiltered(anyString(), anyInt(), eq("myrepo"), eq("java"), isNull(), isNull(), isNull())).thenReturn(List.of());
        var svc = new RetrievalService(embeddingService, vectorRepo, ftsRepo, Optional.empty(), Optional.empty());
        var filters = new MetadataFilterBuilder.Builder().repository("myrepo").language("java").build();
        assertFalse(svc.retrieveHybrid("test", 5, filters).block().isEmpty());
    }
}
