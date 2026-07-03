package com.eka.test.unit.ingestion;

import com.eka.common.domain.enums.SourceType;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.infrastructure.connector.MarkdownConnector;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.OutputStream;
import java.net.InetSocketAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MarkdownConnectorHttpTest {
    private HttpServer server;
    private int port;

    @BeforeEach void setUp() throws Exception {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        port = server.getAddress().getPort();
        server.start();
    }

    @AfterEach void tearDown() { server.stop(0); }

    @Test void fetchesMarkdownFromHttpUrl() {
        server.createContext("/doc.md", exchange -> {
            String body = "# Hello\n\nThis is markdown.";
            exchange.sendResponseHeaders(200, body.length());
            try (OutputStream os = exchange.getResponseBody()) { os.write(body.getBytes()); }
        });
        var docs = new MarkdownConnector().fetch(Source.builder()
            .type(SourceType.MARKDOWN).url("http://localhost:" + port + "/doc.md").build());
        assertFalse(docs.isEmpty());
        assertEquals("Hello", docs.get(0).getTitle());
    }

    @Test void returnsEmptyForConnectionRefused() {
        assertTrue(new MarkdownConnector().fetch(Source.builder()
            .type(SourceType.MARKDOWN).url("http://localhost:1/x.md").build()).isEmpty());
    }
}
