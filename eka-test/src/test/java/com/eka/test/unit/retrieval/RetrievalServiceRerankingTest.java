package com.eka.test.unit.retrieval;

import com.eka.common.application.dto.ChunkResult;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.GraphContextPort;
import com.eka.common.domain.port.RerankingPort;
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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RetrievalServiceRerankingTest {

    @Mock EmbeddingPort embeddingService;
    @Mock VectorSearchRepository vectorRepo;
    @Mock FtsSearchRepository ftsRepo;
    @Mock RerankingPort rerankingPort;

    @Test void rerankingPortIsCalled() {
        when(embeddingService.embed(anyString())).thenReturn(Mono.just(new float[1536]));
        var chunk = new DocumentChunk(); chunk.setId(UUID.randomUUID()); chunk.setContent("content");
        when(vectorRepo.findTopK(anyString(), anyInt())).thenReturn(List.of(chunk));
        when(ftsRepo.findTopKByFts(anyString(), anyInt())).thenReturn(List.of());
        when(rerankingPort.rerank(anyString(), anyList(), anyInt())).thenAnswer(inv -> ((List<ChunkResult>)inv.getArgument(1)).stream().limit((int)inv.getArgument(2)).toList());
        var svc = new RetrievalService(embeddingService, vectorRepo, ftsRepo, Optional.of(rerankingPort), Optional.empty());
        assertFalse(svc.retrieveHybrid("test", 5).block().isEmpty());
        verify(rerankingPort).rerank(anyString(), anyList(), eq(5));
    }

    @Test void withoutRerankingPortReturnsLimited() {
        when(embeddingService.embed(anyString())).thenReturn(Mono.just(new float[1536]));
        var chunk = new DocumentChunk(); chunk.setId(UUID.randomUUID()); chunk.setContent("content");
        when(vectorRepo.findTopK(anyString(), anyInt())).thenReturn(List.of(chunk));
        when(ftsRepo.findTopKByFts(anyString(), anyInt())).thenReturn(List.of());
        var svc = new RetrievalService(embeddingService, vectorRepo, ftsRepo, Optional.empty(), Optional.empty());
        assertEquals(1, svc.retrieveHybrid("test", 5).block().size());
    }
}
