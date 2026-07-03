package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import com.fasterxml.jackson.databind.JsonNode;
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
import java.util.List;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class ConfluenceConnector implements Connector {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Override
    public List<Document> fetch(Source source) {
        var config = parseConfig(source.getConfig());
        String baseUrl = config.get("baseUrl");
        String token = config.get("token");
        String spaceKey = config.get("spaceKey");
        if (baseUrl == null || token == null || spaceKey == null) {
            log.warn("Missing baseUrl/token/spaceKey config for source={}", source.getId());
            return Collections.emptyList();
        }
        try {
            String apiUrl = baseUrl.replaceAll("/$", "") + "/wiki/rest/api/content"
                    + "?spaceKey=" + spaceKey + "&expand=body.storage&limit=100";
            String response = doGet(apiUrl, token);
            JsonNode root = objectMapper.readTree(response);
            List<Document> docs = new ArrayList<>();
            for (JsonNode result : root.get("results")) {
                String title = result.get("title").asText();
                String html = result.path("body").path("storage").path("value").asText("");
                String text = Jsoup.parse(html).text();
                docs.add(Document.builder()
                        .sourceId(source.getId())
                        .title(title)
                        .content(text)
                        .filePath(apiUrl)
                        .fileType("confluence")
                        .language("html")
                        .build());
            }
            return docs;
        } catch (Exception e) {
            log.error("Failed to fetch Confluence pages for source={}", source.getId(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String supportedType() {
        return "CONFLUENCE";
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> parseConfig(String json) {
        if (json == null) return Map.of();
        try { return objectMapper.readValue(json, Map.class); }
        catch (Exception e) { return Map.of(); }
    }

    private String doGet(String url, String token) throws Exception {
        var request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json")
                .GET()
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }
}
