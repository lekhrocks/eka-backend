package com.eka.graph.infrastructure;

import com.eka.common.domain.port.GraphContextPort;
import com.eka.graph.application.service.EntityExtractor;
import com.eka.graph.config.GraphProperties;
import com.eka.graph.domain.model.GraphNode;
import com.eka.graph.domain.port.GraphRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Adapter implementing {@link GraphContextPort} via Neo4j + EntityExtractor.
 * Guarded by eka.graph.enabled — disabled by default.
 */
@Slf4j
@Service
@ConditionalOnProperty(value = "eka.graph.enabled", havingValue = "true")
@RequiredArgsConstructor
public class GraphAdapter implements GraphContextPort {

    private final GraphRepository graphRepository;
    private final EntityExtractor entityExtractor;
    private final GraphProperties graphProperties;

    @PostConstruct
    void init() {
        log.info("Graph RAG enabled (extraction={}, scoreBoost={})",
                graphProperties.getExtractionMode(), graphProperties.getScoreBoost());
    }

    @Override
    public void storeEntities(String chunkId, String content, String filePath, String repository) {
        try {
            // 1. Extract entities
            List<GraphNode> nodes = entityExtractor.extract(content, chunkId, filePath, repository);
            if (nodes.isEmpty()) return;

            // 2. Dedup by (label, repository) — find existing Neo4j nodes
            Map<String, GraphNode> deduped = new LinkedHashMap<>();
            for (GraphNode node : nodes) {
                var existing = graphRepository.findByLabelAndRepository(node.getLabel(), node.getRepository());
                GraphNode saved = existing.isEmpty()
                        ? graphRepository.save(node)
                        : existing.get(0);
                deduped.put(saved.getLabel(), saved);
            }

            // 3. Batch persist relationships
            var relations = entityExtractor.inferRelationships(content, nodes, repository);
            if (!relations.isEmpty()) {
                // Resolve relationship targets
                for (var rel : relations) {
                    GraphNode source = deduped.get(rel.sourceLabel());
                    if (source == null) continue;
                    GraphNode target = deduped.get(rel.targetLabel());
                    if (target == null) {
                        // Target may be a known external entity — look up or create
                        var existing = graphRepository.findByLabelAndRepository(rel.targetLabel(), repository);
                        target = existing.isEmpty()
                                ? graphRepository.save(new GraphNode(rel.targetLabel(), "REFERENCE", chunkId, filePath, repository))
                                : existing.get(0);
                        deduped.putIfAbsent(target.getLabel(), target);
                    }
                    source.addRelated(target);
                }
                // Save all updated sources in batch
                graphRepository.saveAll(deduped.values());
            }

            log.debug("Stored {} graph entities for chunk={}", deduped.size(), chunkId);
        } catch (Exception e) {
            log.warn("Graph storage failed for chunk={}: {}", chunkId, e.getMessage());
        }
    }

    @Override
    public Map<String, List<String>> findRelated(String query, int limit) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        try {
            // First pass: direct substring search
            var nodes = graphRepository.searchByLabelOrType(query, limit);
            for (GraphNode node : nodes) {
                result.computeIfAbsent(node.getType(), k -> new ArrayList<>()).add(labelWithContent(node));
            }
            // Second pass: best match → traverse relationships
            if (!nodes.isEmpty()) {
                var related = graphRepository.findRelatedByLabel(nodes.get(0).getLabel());
                for (GraphNode node : related) {
                    if (result.values().stream().noneMatch(l -> l.contains(node.getLabel()))) {
                        result.computeIfAbsent(node.getType() + "_RELATED", k -> new ArrayList<>())
                                .add(labelWithContent(node));
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Graph search failed: {}", e.getMessage());
        }
        return result;
    }

    @Override
    public List<String> findRelatedEntities(String filePath, int limit) {
        List<String> result = new ArrayList<>();
        try {
            var related = graphRepository.findRelatedByFilePath(filePath);
            for (GraphNode node : related) {
                result.add(labelWithContent(node));
                if (result.size() >= limit) break;
            }
        } catch (Exception e) {
            log.warn("Graph traversal failed for {}: {}", filePath, e.getMessage());
        }
        return result;
    }

    /** Delete all graph nodes for a repository (called before re-ingestion). */
    public void deleteByRepository(String repository) {
        graphRepository.deleteByRepository(repository);
        log.debug("Deleted graph nodes for repository={}", repository);
    }

    private static String labelWithContent(GraphNode node) {
        String base = node.getType() + ": " + node.getLabel();
        if (node.getContent() != null && !node.getContent().isBlank()) {
            base += " (" + node.getContent() + ")";
        }
        return base;
    }
}
