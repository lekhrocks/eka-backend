package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
public class JiraConnector implements Connector {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Override
    public List<Document> fetch(Source source) {
        var config = parseConfig(source.getConfig());
        String baseUrl = config.get("baseUrl");
        String token = config.get("token");
        String jql = config.getOrDefault("jql", "");
        if (baseUrl == null || token == null) {
            log.warn("Missing baseUrl/token config for source={}", source.getId());
            return Collections.emptyList();
        }
        try {
            String apiUrl = baseUrl.replaceAll("/$", "")
                    + "/rest/api/2/search?maxResults=100&jql=" + java.net.URLEncoder.encode(jql, "UTF-8");
            String response = doGet(apiUrl, token);
            JsonNode root = objectMapper.readTree(response);
            List<Document> docs = new ArrayList<>();
            for (JsonNode issue : root.get("issues")) {
                String key = issue.get("key").asText();
                JsonNode fields = issue.get("fields");
                String summary = fields.get("summary").asText();
                String desc = fields.path("description").asText("");
                String status = fields.path("status").path("name").asText("");
                String content = "Status: " + status + "\n\n" + desc;
                docs.add(Document.builder()
                        .sourceId(source.getId())
                        .title(key + ": " + summary)
                        .content(content)
                        .filePath(apiUrl)
                        .fileType("jira")
                        .language("text")
                        .build());
            }
            return docs;
        } catch (Exception e) {
            log.error("Failed to fetch Jira issues for source={}", source.getId(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String supportedType() {
        return "JIRA";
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
