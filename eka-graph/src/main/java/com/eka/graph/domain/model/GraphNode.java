package com.eka.graph.domain.model;

import org.springframework.data.neo4j.core.schema.Id;
import org.springframework.data.neo4j.core.schema.Node;
import org.springframework.data.neo4j.core.schema.Relationship;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** A node in the knowledge graph — represents a code entity (class, function, API, concept, etc.). */
@Node("KnowledgeNode")
public class GraphNode {

    @Id
    private String id;

    private String label;

    /** CLASS, FUNCTION, API, IMPORT, REFERENCE */
    private String type;

    private String sourceChunkId;

    private String filePath;

    private String repository;

    /** First 200 chars of source content for quick context. */
    private String content;

    @Relationship(type = "RELATES_TO", direction = Relationship.Direction.OUTGOING)
    private List<GraphNode> related = new ArrayList<>();

    public GraphNode() {}

    public GraphNode(String label, String type, String sourceChunkId, String filePath, String repository) {
        this(label, type, sourceChunkId, filePath, repository, null);
    }

    public GraphNode(String label, String type, String sourceChunkId, String filePath, String repository, String content) {
        this.id = "node_" + UUID.randomUUID();
        this.label = label;
        this.type = type;
        this.sourceChunkId = sourceChunkId;
        this.filePath = filePath;
        this.repository = repository;
        this.content = content != null && content.length() > 200 ? content.substring(0, 200) : content;
    }

    public String getId() { return id; }
    public String getLabel() { return label; }
    public String getType() { return type; }
    public String getSourceChunkId() { return sourceChunkId; }
    public String getFilePath() { return filePath; }
    public String getRepository() { return repository; }
    public String getContent() { return content; }
    public List<GraphNode> getRelated() { return related; }

    public void setRelated(List<GraphNode> related) { this.related = related; }
    public void addRelated(GraphNode node) { this.related.add(node); }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GraphNode that)) return false;
        return Objects.equals(label, that.label)
                && Objects.equals(filePath, that.filePath)
                && Objects.equals(type, that.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(label, filePath, type);
    }
}
