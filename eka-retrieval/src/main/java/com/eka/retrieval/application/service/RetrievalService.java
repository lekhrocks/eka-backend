package com.eka.retrieval.application.service;

import com.eka.common.application.dto.ChunkResult;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.domain.port.GraphContextPort;
import com.eka.common.domain.port.RerankingPort;
import com.eka.retrieval.infrastructure.persistence.FtsSearchRepository;
import com.eka.retrieval.infrastructure.persistence.VectorSearchRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RetrievalService {

    private static final Logger log = LoggerFactory.getLogger(RetrievalService.class);
    private static final int RRF_K = 60;

    private final EmbeddingPort              embeddingService;
    private final VectorSearchRepository    vectorSearchRepository;
    private final FtsSearchRepository       ftsSearchRepository;
    private final Optional<RerankingPort>   rerankingPort;
    private final Optional<GraphContextPort> graphContextPort;

    @Value("${eka.graph.score-boost:1.0}")
    private double graphScoreBoost;

    // -------------------------------------------------------------------------
    // Public API — all return Mono to keep callers off the event loop
    // -------------------------------------------------------------------------

    /** Semantic-only search — no FTS, no reranking. */
    public Mono<List<ChunkResult>> retrieve(String query, int topK) {
        return embeddingService.embed(query)
                .map(this::toVectorString)
                .flatMap(vector -> async(() -> vectorSearchRepository.findTopK(vector, topK)
                        .stream().map(this::toChunkResult).toList()))
                .onErrorResume(e -> {
                    log.warn("Semantic search failed, returning empty", e);
                    return Mono.just(List.<ChunkResult>of());
                });
    }

    /** Hybrid search without metadata filters. */
    public Mono<List<ChunkResult>> retrieveHybrid(String query, int topK) {
        return retrieveHybrid(query, topK, null);
    }

    /**
     * Hybrid search with metadata filters. Runs semantic + FTS in parallel (non-blocking),
     * merges via reciprocal rank fusion, then reranks if a reranking port is configured.
     * Falls back to FTS-only when the embedding provider is unavailable.
     */
    public Mono<List<ChunkResult>> retrieveHybrid(String query, int topK, MetadataFilterBuilder filters) {
        Mono<List<DocumentChunk>> semantic = semanticSearch(query, topK * 2, filters)
                .onErrorResume(e -> {
                    log.warn("Semantic branch failed — degrading to FTS-only", e);
                    return Mono.just(List.<DocumentChunk>of());
                });
        Mono<List<DocumentChunk>> fts = ftsSearch(query, topK * 2, filters);

        return Mono.zip(semantic, fts)
                .map(t -> mergeAndRerank(query, topK, t.getT1(), t.getT2()));
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private Mono<List<DocumentChunk>> semanticSearch(String query, int topK, MetadataFilterBuilder filters) {
        return embeddingService.embed(query)
                .map(this::toVectorString)
                .flatMap(vector -> async(() -> filters == null || filters.isEmpty()
                        ? vectorSearchRepository.findTopK(vector, topK)
                        : vectorSearchRepository.findTopKFiltered(
                            vector, topK,
                            filters.repository(), filters.language(),
                            filters.branch(), filters.section(),
                            filters.teamName())));
    }

    private Mono<List<DocumentChunk>> ftsSearch(String query, int topK, MetadataFilterBuilder filters) {
        return async(() -> filters == null || filters.isEmpty()
                ? ftsSearchRepository.findTopKByFts(query, topK)
                : ftsSearchRepository.findTopKByFtsFiltered(
                        query, topK,
                        filters.repository(), filters.language(),
                        filters.branch(), filters.section(),
                        filters.teamName()));
    }

    private List<ChunkResult> mergeAndRerank(String query, int topK,
                                              List<DocumentChunk> semantic,
                                              List<DocumentChunk> fts) {
        Map<UUID, ScoredChunk> merged = new LinkedHashMap<>();
        rrfAdd(merged, semantic);
        rrfAdd(merged, fts);
        List<ChunkResult> mergedList = merged.values().stream()
                .sorted((a, b) -> Double.compare(b.score, a.score))
                .limit((long) topK * 2)
                .map(sc -> toChunkResult(sc.chunk, sc.score))
                .toList();

        // Augment with graph context: find related entities + apply score boost
        List<ChunkResult> augmented = graphContextPort
                .map(graph -> mergedList.stream().map(r -> {
                    List<String> related = graph.findRelatedEntities(
                            r.metadata().getOrDefault("filePath", ""), 3);
                    if (!related.isEmpty()) {
                        double boosted = r.score() > 0 ? r.score() * graphScoreBoost : r.score();
                        Map<String, String> meta = new LinkedHashMap<>(r.metadata());
                        meta.put("relatedEntities", String.join(", ", related));
                        return new ChunkResult(r.chunkId(), r.content(), boosted,
                                java.util.Collections.unmodifiableMap(meta));
                    }
                    return r;
                }).toList())
                .orElse(mergedList);

        return rerankingPort
                .map(port -> port.rerank(query, augmented, topK))
                .orElse(augmented.stream().limit(topK).toList());
    }

    private void rrfAdd(Map<UUID, ScoredChunk> merged, List<DocumentChunk> chunks) {
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk c = chunks.get(i);
            merged.merge(c.getId(), new ScoredChunk(c, 1.0 / (RRF_K + i)),
                    (a, b) -> new ScoredChunk(a.chunk, a.score + b.score));
        }
    }

    /** Run a blocking JPA/Hibernate callable off the event loop. */
    private <T> Mono<T> async(java.util.concurrent.Callable<T> callable) {
        return Mono.fromCallable(callable).subscribeOn(Schedulers.boundedElastic());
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
