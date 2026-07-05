package com.eka.common.domain.port;

import java.util.List;
import java.util.Map;

/**
 * Port for knowledge graph operations — entity extraction during ingestion
 * and graph traversal during retrieval.
 */
public interface GraphContextPort {

    /** Store extracted entities for a chunk. */
    void storeEntities(String chunkId, String content, String filePath, String repository);

    /** Find related entities for a query — returns node labels grouped by type (CLASS, FUNCTION, API, etc.). */
    Map<String, List<String>> findRelated(String query, int limit);

    /** Find entities related to a specific file path. */
    List<String> findRelatedEntities(String filePath, int limit);

    /** Delete all graph nodes for a repository (called on re-ingestion). */
    default void deleteByRepository(String repository) {}
}