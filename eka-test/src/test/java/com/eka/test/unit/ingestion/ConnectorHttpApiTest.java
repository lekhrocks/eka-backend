package com.eka.test.unit.ingestion;

import com.eka.common.domain.enums.SourceType;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.infrastructure.connector.ConfluenceConnector;
import com.eka.ingestion.infrastructure.connector.GitLabConnector;
import com.eka.ingestion.infrastructure.connector.JiraConnector;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConnectorHttpApiTest {
    private HttpServer server;
    private int port;
    private final ObjectMapper mapper = new ObjectMapper();

    @BeforeEach void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        port = server.getAddress().getPort();
        server.start();
    }

    @AfterEach void tearDown() { server.stop(0); }

    @Test void confluenceFetchesPages() throws Exception {
        String body = mapper.writeValueAsString(Map.of("results", List.of(
            Map.of("title", "Test Page", "body", Map.of("storage", Map.of("value", "<p>Hello</p>")))
        )));
        server.createContext("/wiki/rest/api/content", exchange -> {
            exchange.sendResponseHeaders(200, body.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(body.getBytes()); }
        });
        var docs = new ConfluenceConnector(mapper).fetch(Source.builder().type(SourceType.CONFLUENCE)
            .config("{\"baseUrl\":\"http://localhost:" + port + "\",\"token\":\"x\",\"spaceKey\":\"DEV\"}").build());
        assertFalse(docs.isEmpty());
        assertEquals("Test Page", docs.get(0).getTitle());
    }

    @Test void jiraFetchesIssues() throws Exception {
        String body = mapper.writeValueAsString(Map.of("issues", List.of(
            Map.of("key", "PROJ-123", "fields", Map.of("summary", "Fix bug", "description", "Need to fix", "status", Map.of("name", "Open")))
        )));
        server.createContext("/rest/api/2/search", exchange -> {
            exchange.sendResponseHeaders(200, body.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(body.getBytes()); }
        });
        var docs = new JiraConnector(mapper).fetch(Source.builder().type(SourceType.JIRA)
            .config("{\"baseUrl\":\"http://localhost:" + port + "\",\"token\":\"x\"}").build());
        assertFalse(docs.isEmpty());
        assertTrue(docs.get(0).getTitle().contains("PROJ-123"));
    }

    @Test void gitLabFetchesEmptyRepo() throws Exception {
        String projectJson = mapper.writeValueAsString(Map.of("path_with_namespace", "my-group/my-project"));
        server.createContext("/api/v4/projects/123", exchange -> {
            exchange.sendResponseHeaders(200, projectJson.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(projectJson.getBytes()); }
        });
        // Empty tree
        server.createContext("/api/v4/projects/123/repository/tree", exchange -> {
            String body = "[]";
            exchange.sendResponseHeaders(200, body.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(body.getBytes()); }
        });
        var docs = new GitLabConnector(mapper).fetch(Source.builder().type(SourceType.GITLAB)
            .config("{\"host\":\"http://localhost:" + port + "\",\"token\":\"x\",\"projectId\":\"123\"}").build());
        assertTrue(docs.isEmpty());
    }
}
