package com.eka.graph.infrastructure;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.neo4j.driver.Driver;
import org.neo4j.driver.SessionConfig;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Creates Neo4j indices for KnowledgeNode on startup. Idempotent — IF NOT EXISTS. */
@Slf4j
@Component
@ConditionalOnProperty(value = "eka.graph.enabled", havingValue = "true")
@RequiredArgsConstructor
public class Neo4jIndexInitializer {

    private final Driver neo4jDriver;

    @PostConstruct
    void init() {
        try (var session = neo4jDriver.session(SessionConfig.defaultConfig())) {
            session.executeWrite(tx -> tx.run(
                    "CREATE INDEX knowledge_node_label IF NOT EXISTS FOR (n:KnowledgeNode) ON (n.label)"));
            session.executeWrite(tx -> tx.run(
                    "CREATE INDEX knowledge_node_filepath IF NOT EXISTS FOR (n:KnowledgeNode) ON (n.filePath)"));
            session.executeWrite(tx -> tx.run(
                    "CREATE INDEX knowledge_node_repo_label IF NOT EXISTS FOR (n:KnowledgeNode) ON (n.repository, n.label)"));
            log.info("Neo4j indices initialized for KnowledgeNode");
        } catch (Exception e) {
            log.warn("Failed to create Neo4j indices (non-fatal): {}", e.getMessage());
        }
    }
}
