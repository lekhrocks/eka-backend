package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class WebConnector implements Connector {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private static final int MAX_DEPTH = 2;
    private static final int MAX_PAGES = 50;
    private static final long RATE_LIMIT_MS = 1000;

    @Override
    public List<Document> fetch(Source source) {
        var config = parseConfig(source.getConfig());
        String url = config.get("url");
        if (url == null) {
            log.warn("No url in config for source={}", source.getId());
            return Collections.emptyList();
        }
        List<Document> docs = new ArrayList<>();
        Set<String> visited = new HashSet<>();
        crawl(url, 0, source.getId(), docs, visited);
        return docs;
    }

    @Override
    public String supportedType() {
        return "WEB";
    }

    private void crawl(String url, int depth, UUID sourceId,
                       List<Document> docs, Set<String> visited) {
        if (depth > MAX_DEPTH || docs.size() >= MAX_PAGES || visited.contains(url)) return;
        visited.add(url);
        try {
            Thread.sleep(RATE_LIMIT_MS);
            var request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("User-Agent", "EKA-Bot/1.0")
                    .GET()
                    .build();
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            var doc = Jsoup.parse(response.body());
            docs.add(Document.builder()
                    .sourceId(sourceId)
                    .title(doc.title())
                    .content(doc.text())
                    .filePath(url)
                    .fileType("web")
                    .language("html")
                    .build());
            if (depth < MAX_DEPTH) {
                for (var link : doc.select("a[href]")) {
                    String href = link.absUrl("href");
                    if (!href.isEmpty() && href.startsWith("http") && !visited.contains(href)) {
                        crawl(href, depth + 1, sourceId, docs, visited);
                    }
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (Exception e) {
            log.warn("Failed to fetch {}", url, e);
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> parseConfig(String json) {
        if (json == null) return Map.of();
        try { return objectMapper.readValue(json, Map.class); }
        catch (Exception e) { return Map.of(); }
    }
}
