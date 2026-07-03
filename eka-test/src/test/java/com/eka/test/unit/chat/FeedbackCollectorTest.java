package com.eka.test.unit.chat;

import com.eka.chat.application.service.FeedbackCollector;
import com.eka.common.application.dto.ChunkResult;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FeedbackCollectorTest {

    @Mock EntityManager entityManager;
    @Mock Query query;

    @Test
    void recordSignalExecutesInsert() {
        when(entityManager.createNativeQuery(anyString())).thenReturn(query);
        when(query.setParameter(anyString(), any())).thenReturn(query);

        var collector = new FeedbackCollector(entityManager);
        var chunks = List.of(new ChunkResult(UUID.randomUUID(), "content", 0.5, Map.of()));
        collector.recordSignal("test query", chunks, 5, null);

        verify(entityManager).createNativeQuery(anyString());
        verify(query, atLeast(3)).setParameter(anyString(), any());
        verify(query).executeUpdate();
    }
}
