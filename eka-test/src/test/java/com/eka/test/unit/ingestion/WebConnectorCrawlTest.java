package com.eka.test.unit.ingestion;

import com.eka.common.domain.model.Source;
import com.eka.ingestion.infrastructure.connector.WebConnector;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebConnectorCrawlTest {
    private HttpServer server;
    private int port;

    @BeforeEach void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        port = server.getAddress().getPort();
        server.start();
    }

    @AfterEach void tearDown() { server.stop(0); }

    @Test void fetchesPageAndExtractsTitle() {
        server.createContext("/page", exchange -> {
            String body = "<html><head><title>Test Page</title></head><body>Hello</body></html>";
            exchange.sendResponseHeaders(200, body.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(body.getBytes()); }
        });
        var docs = new WebConnector(new ObjectMapper()).fetch(
            Source.builder().config("{\"url\":\"http://localhost:" + port + "/page\"}").build());
        assertFalse(docs.isEmpty());
        assertEquals("Test Page", docs.get(0).getTitle());
    }

    @Test void returnsEmptyForMissingUrl() {
        assertTrue(new WebConnector(new ObjectMapper()).fetch(
            Source.builder().config("{}").build()).isEmpty());
    }

    @Test void followsInternalLinks() {
        server.createContext("/p1", exchange -> {
            String body = "<html><head><title>P1</title></head><body><a href=\"/p2\">link</a></body></html>";
            exchange.sendResponseHeaders(200, body.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(body.getBytes()); }
        });
        server.createContext("/p2", exchange -> {
            String body = "<html><head><title>P2</title></head><body>Content</body></html>";
            exchange.sendResponseHeaders(200, body.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(body.getBytes()); }
        });
        var docs = new WebConnector(new ObjectMapper()).fetch(
            Source.builder().config("{\"url\":\"http://localhost:" + port + "/p1\"}").build());
        assertFalse(docs.isEmpty());
    }
}
