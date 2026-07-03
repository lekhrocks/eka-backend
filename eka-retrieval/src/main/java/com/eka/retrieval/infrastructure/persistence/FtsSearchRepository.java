package com.eka.retrieval.infrastructure.persistence;

import com.eka.common.domain.model.DocumentChunk;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface FtsSearchRepository extends JpaRepository<DocumentChunk, UUID> {

    /** Unfiltered full-text search using the GIN index. */
    @Query(value = """
            SELECT dc.id FROM document_chunks dc
            WHERE to_tsvector('english', dc.content) @@ plainto_tsquery('english', :query)
            ORDER BY ts_rank(to_tsvector('english', dc.content),
                             plainto_tsquery('english', :query)) DESC
            LIMIT :topK
            """, nativeQuery = true)
    List<UUID> findTopKIdsByFts(
            @Param("query") String query,
            @Param("topK")  int    topK);

    /**
     * Filtered full-text search — includes the most common metadata predicates
     * as nullable parameters so a single query handles both filtered and
     * unfiltered cases without dynamic SQL.
     */
    @Query(value = """
            SELECT dc.id FROM document_chunks dc
            WHERE to_tsvector('english', dc.content) @@ plainto_tsquery('english', :query)
              AND (:repository IS NULL OR dc.repository = :repository)
              AND (:language   IS NULL OR dc.language   = :language)
            ORDER BY ts_rank(to_tsvector('english', dc.content),
                             plainto_tsquery('english', :query)) DESC
            LIMIT :topK
            """, nativeQuery = true)
    List<UUID> findTopKIdsByFtsFiltered(
            @Param("query")      String query,
            @Param("topK")       int    topK,
            @Param("repository") String repository,
            @Param("language")   String language);
}
