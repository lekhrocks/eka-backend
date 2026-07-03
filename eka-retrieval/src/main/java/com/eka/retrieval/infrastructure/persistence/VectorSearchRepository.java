package com.eka.retrieval.infrastructure.persistence;

import com.eka.common.domain.model.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface VectorSearchRepository extends JpaRepository<DocumentChunk, UUID> {

    /** Unfiltered cosine ANN search — uses ivfflat index. */
    @Query(value = """
            SELECT * FROM document_chunks
            ORDER BY embedding <=> :embedding::vector
            LIMIT :topK
            """, nativeQuery = true)
    List<DocumentChunk> findTopK(
            @Param("embedding") String embedding,
            @Param("topK") int topK);

    /**
     * Filtered cosine ANN search.
     * The filter fragment is built by {@code MetadataFilterBuilder} and
     * appended after the base WHERE 1=1 clause (e.g. " AND repository = ?").
     *
     * Note: Spring Data does not support dynamic native WHERE clauses via
     * @Query + SpEL for arbitrary SQL fragments, so callers that need filters
     * use {@link com.eka.retrieval.application.service.RetrievalService#semanticSearchFiltered}
     * which executes a native query through EntityManager directly.
     *
     * This overload is kept for simple single-filter cases via JPQL named params.
     */
    @Query(value = """
            SELECT * FROM document_chunks
            WHERE (:repository IS NULL OR repository = :repository)
              AND (:language   IS NULL OR language   = :language)
            ORDER BY embedding <=> :embedding::vector
            LIMIT :topK
            """, nativeQuery = true)
    List<DocumentChunk> findTopKFiltered(
            @Param("embedding")   String embedding,
            @Param("topK")        int    topK,
            @Param("repository")  String repository,
            @Param("language")    String language);
}
