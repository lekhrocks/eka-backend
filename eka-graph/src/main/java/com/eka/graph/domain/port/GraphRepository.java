package com.eka.graph.domain.port;

import com.eka.graph.domain.model.GraphNode;
import org.springframework.data.neo4j.repository.Neo4jRepository;
import org.springframework.data.neo4j.repository.query.Query;

import java.util.List;

public interface GraphRepository extends Neo4jRepository<GraphNode, String> {

    List<GraphNode> findByRepository(String repository);

    List<GraphNode> findByType(String type);

    @Query("MATCH (n:KnowledgeNode) WHERE n.label CONTAINS $query OR n.type CONTAINS $query RETURN n LIMIT $limit")
    List<GraphNode> searchByLabelOrType(String query, int limit);

    @Query("MATCH (n:KnowledgeNode) WHERE n.filePath = $filePath RETURN n LIMIT $limit")
    List<GraphNode> findByFilePath(String filePath, int limit);

    @Query("MATCH (n:KnowledgeNode {label: $label, repository: $repository}) RETURN n LIMIT 1")
    List<GraphNode> findByLabelAndRepository(String label, String repository);

    @Query("MATCH (n:KnowledgeNode)-[:RELATES_TO]->(related) WHERE n.label = $label RETURN related")
    List<GraphNode> findRelatedByLabel(String label);

    @Query("MATCH (n:KnowledgeNode {filePath: $filePath})-[:RELATES_TO]->(related) RETURN DISTINCT related")
    List<GraphNode> findRelatedByFilePath(String filePath);

    @Query("MATCH (n:KnowledgeNode {repository: $repository}) DETACH DELETE n")
    void deleteByRepository(String repository);

    @Query("MATCH (n:KnowledgeNode) WHERE n.sourceChunkId STARTS WITH $prefix DETACH DELETE n")
    void deleteBySourceChunkIdPrefix(String prefix);
}
