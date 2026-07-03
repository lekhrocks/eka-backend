package com.eka.retrieval.application.service;

import com.eka.common.application.dto.ChunkResult;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.RerankingPort;
import com.eka.retrieval.infrastructure.persistence.FtsSearchRepository;
import com.eka.retrieval.infrastructure.persistence.VectorSearchRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class RetrievalService {

    private final EmbeddingPort              embeddingService;
    private final VectorSearchRepository     vectorSearchRepository;
    private final FtsSearchRepository        ftsSearchRepository;
    private final VectorSearchRepository     chunkRepository;
    private final Optional<RerankingPort>    rerankingPort;

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /** Semantic-only search — no FTS, no reranking. */
    public List<ChunkResult> retrieve(String query, int topK) {
        String vectorStr = toVectorString(embeddingService.embed(query));
        return vectorSearchRepository.findTopK(vectorStr, topK)
                .stream()
                .map(this::toChunkResult)
                .toList();
    }

    /** Hybrid search without metadata filters. */
    public List<ChunkResult> retrieveHybrid(String query, int topK) {
        CompletableFuture<List<DocumentChunk>> sem =
                CompletableFuture.supplyAsync(() -> semanticSearch(query, topK * 2));
        CompletableFuture<List<DocumentChunk>> fts =
                CompletableFuture.supplyAsync(() -> ftsSearch(query, topK * 2));
        return mergeAndRerank(query, topK, sem.join(), fts.join());
    }

    /**
     * Hybrid search with optional metadata filters (repo + language).
     * Uses the filtered query overloads in each repository.
     */
    public List<ChunkResult> retrieveHybrid(String query, int topK, MetadataFilterBuilder filters) {
        String repo     = null;
        String language = null;

        if (filters != null && !filters.isEmpty()) {
            List<Object> params = filters.params();
            String sql = filters.sql();
            int repoIdx = sql.indexOf("repository = ?");
            int langIdx = sql.indexOf("language = ?");
            if (repoIdx >= 0 && !params.isEmpty())
                repo = (String) params.get(0);
            if (langIdx >= 0)
                language = (String) params.get(repoIdx >= 0 ? 1 : 0);
        }

        final String r = repo;
        final String l = language;

        CompletableFuture<List<DocumentChunk>> sem =
                CompletableFuture.supplyAsync(() -> semanticSearchFiltered(query, topK * 2, r, l));
        CompletableFuture<List<DocumentChunk>> fts =
                CompletableFuture.supplyAsync(() -> ftsSearchFiltered(query, topK * 2, r, l));
        return mergeAndRerank(query, topK, sem.join(), fts.join());
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private List<DocumentChunk> semanticSearch(String query, int topK) {
        String vectorStr = toVectorString(embeddingService.embed(query));
        return vectorSearchRepository.findTopK(vectorStr, topK);
    }

    private List<DocumentChunk> semanticSearchFiltered(String query, int topK,
                                                        String repo, String language) {
        String vectorStr = toVectorString(embeddingService.embed(query));
        return vectorSearchRepository.findTopKFiltered(vectorStr, topK, repo, language);
    }

    private List<DocumentChunk> ftsSearch(String query, int topK) {
        List<UUID> ids = ftsSearchRepository.findTopKIdsByFts(query, topK);
        if (ids.isEmpty()) return List.of();
        Map<UUID, DocumentChunk> map = chunkRepository.findAllById(ids)
                .stream().collect(Collectors.toMap(DocumentChunk::getId, c -> c));
        return ids.stream().map(map::get).filter(Objects::nonNull).toList();
    }

    private List<DocumentChunk> ftsSearchFiltered(String query, int topK,
                                                   String repo, String language) {
        List<UUID> ids = ftsSearchRepository.findTopKIdsByFtsFiltered(query, topK, repo, language);
        if (ids.isEmpty()) return List.of();
        Map<UUID, DocumentChunk> map = chunkRepository.findAllById(ids)
                .stream().collect(Collectors.toMap(DocumentChunk::getId, c -> c));
        return ids.stream().map(map::get).filter(Objects::nonNull).toList();
    }

    private List<ChunkResult> mergeAndRerank(String query, int topK,
                                              List<DocumentChunk> semantic,
                                              List<DocumentChunk> fts) {
        Map<UUID, ScoredChunk> merged = new LinkedHashMap<>();
        for (int i = 0; i < semantic.size(); i++) {
            DocumentChunk c = semantic.get(i);
            merged.merge(c.getId(), new ScoredChunk(c, 1.0 / (60 + i)),
                    (a, b) -> new ScoredChunk(a.chunk, a.score + b.score));
        }
        for (int i = 0; i < fts.size(); i++) {
            DocumentChunk c = fts.get(i);
            merged.merge(c.getId(), new ScoredChunk(c, 1.0 / (60 + i)),
                    (a, b) -> new ScoredChunk(a.chunk, a.score + b.score));
        }
        List<ChunkResult> mergedList = merged.values().stream()
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .limit((long) topK * 2)
                .map(sc -> toChunkResult(sc.chunk, sc.score))
                .toList();
        return rerankingPort
                .map(port -> port.rerank(query, mergedList, topK))
                .orElse(mergedList.stream().limit(topK).toList());
    }

    private String toVectorString(float[] vector) {
        StringJoiner sj = new StringJoiner(",", "[", "]");
        for (float v : vector) sj.add(String.valueOf(v));
        return sj.toString();
    }

    private ChunkResult toChunkResult(DocumentChunk chunk) {
        return toChunkResult(chunk, 0.0);
    }

    private ChunkResult toChunkResult(DocumentChunk chunk, double score) {
        return new ChunkResult(chunk.getId(), chunk.getContent(), score, buildMetadata(chunk));
    }

    private Map<String, String> buildMetadata(DocumentChunk chunk) {
        return Map.of(
                "repository", chunk.getRepository() != null ? chunk.getRepository() : "",
                "filePath",   chunk.getFilePath()   != null ? chunk.getFilePath()   : "",
                "language",   chunk.getLanguage()   != null ? chunk.getLanguage()   : "",
                "section",    chunk.getSection()    != null ? chunk.getSection()    : ""
        );
    }

    private record ScoredChunk(DocumentChunk chunk, double score) {}
}
