package com.eka.chat.application.service;

import com.eka.common.application.dto.ChunkResult;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class FeedbackCollector {

    private final EntityManager entityManager;

    public void recordSignal(String query, List<ChunkResult> chunks, Integer rating, UUID clickedChunkId) {
        String chunkIds = chunks.stream()
                .map(c -> "'" + c.chunkId().toString() + "'")
                .collect(Collectors.joining(",", "{", "}"));
        String sql = "INSERT INTO reranker_signals (query, chunk_ids, clicked_chunk_id, rating, implicit) "
                + "VALUES (:query, :chunkIds::uuid[], :clickedChunkId, :rating, :implicit)";
        Query q = entityManager.createNativeQuery(sql);
        q.setParameter("query", query);
        q.setParameter("chunkIds", chunkIds);
        q.setParameter("clickedChunkId", clickedChunkId);
        q.setParameter("rating", rating);
        q.setParameter("implicit", clickedChunkId != null);
        q.executeUpdate();
    }
}
