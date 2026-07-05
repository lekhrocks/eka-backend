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
            SELECT * FROM document_chunks dc
            WHERE to_tsvector('english', dc.content) @@ plainto_tsquery('english', :query)
            ORDER BY ts_rank(to_tsvector('english', dc.content),
                             plainto_tsquery('english', :query)) DESC
            LIMIT :topK
            """, nativeQuery = true)
    List<DocumentChunk> findTopKByFts(
            @Param("query") String query,
            @Param("topK")  int    topK);

    /**
     * Filtered full-text search — nullable params widen each dimension.
     * fileType/tags unsupported (parent/column-array) — logged not dropped.
     */
    @Query(value = """
            SELECT * FROM document_chunks dc
            WHERE to_tsvector('english', dc.content) @@ plainto_tsquery('english', :query)
              AND (:repository IS NULL OR dc.repository = :repository)
              AND (:language   IS NULL OR dc.language   = :language)
              AND (:branch     IS NULL OR dc.branch     = :branch)
              AND (:section    IS NULL OR dc.section    = :section)
              AND (:teamName  IS NULL OR dc.team_name  = :teamName)
            ORDER BY ts_rank(to_tsvector('english', dc.content),
                             plainto_tsquery('english', :query)) DESC
            LIMIT :topK
            """, nativeQuery = true)
    List<DocumentChunk> findTopKByFtsFiltered(
            @Param("query")      String query,
            @Param("topK")       int    topK,
            @Param("repository") String repository,
            @Param("language")   String language,
            @Param("branch")     String branch,
            @Param("section")    String section,
            @Param("teamName")   String teamName);
}
