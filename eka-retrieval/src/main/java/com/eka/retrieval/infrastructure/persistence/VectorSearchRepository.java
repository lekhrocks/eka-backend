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
     * Filtered cosine ANN search. repository/language/branch/section are nullable;
     * a null parameter widens that dimension. fileType and tags are not supported
     * here (fileType lives on the parent document; tags need array binding) — logged
     * as unsupported in RetrievalService rather than silently dropped.
     */
    @Query(value = """
            SELECT * FROM document_chunks
            WHERE (:repository IS NULL OR repository = :repository)
              AND (:language   IS NULL OR language   = :language)
              AND (:branch     IS NULL OR branch     = :branch)
              AND (:section    IS NULL OR section    = :section)
              AND (:teamName  IS NULL OR team_name  = :teamName)
            ORDER BY embedding <=> :embedding::vector
            LIMIT :topK
            """, nativeQuery = true)
    List<DocumentChunk> findTopKFiltered(
            @Param("embedding")   String embedding,
            @Param("topK")        int    topK,
            @Param("repository")  String repository,
            @Param("language")    String language,
            @Param("branch")      String branch,
            @Param("section")     String section,
            @Param("teamName")    String teamName);
}
