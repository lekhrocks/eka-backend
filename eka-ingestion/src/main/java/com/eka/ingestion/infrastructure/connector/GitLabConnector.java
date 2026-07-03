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
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class GitLabConnector implements Connector {

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            ".java", ".ts", ".tsx", ".js", ".jsx", ".py",
            ".md", ".yaml", ".yml", ".json", ".xml");
    private static final Set<String> EXCLUDED_DIRS = Set.of(
            "node_modules", ".git", "dist", "build", "target", "__pycache__");
    private static final int MAX_FILE_SIZE = 1_024_000;
    private static final Map<String, String> EXT_TO_LANG = Map.ofEntries(
            Map.entry(".java", "java"), Map.entry(".ts", "typescript"),
            Map.entry(".tsx", "typescript"), Map.entry(".js", "javascript"),
            Map.entry(".jsx", "javascript"), Map.entry(".py", "python"),
            Map.entry(".md", "markdown"), Map.entry(".yaml", "yaml"),
            Map.entry(".yml", "yaml"), Map.entry(".json", "json"),
            Map.entry(".xml", "xml"));

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient = HttpClient.newHttpClient();

    @Override
    public List<Document> fetch(Source source) {
        var config = parseConfig(source.getConfig());
        String host = config.get("host");
        String token = config.get("token");
        String projectId = config.get("projectId");
        String branch = config.getOrDefault("branch", "main");
        if (host == null || token == null || projectId == null) {
            log.warn("Missing host/token/projectId config for source={}", source.getId());
            return Collections.emptyList();
        }
        try {
            String baseUrl = host.replaceAll("/$", "");
            String repoName = getProjectName(baseUrl, token, projectId);
            List<Document> docs = new ArrayList<>();
            traverse(baseUrl, token, projectId, branch, "", repoName, source.getId(), docs);
            return docs;
        } catch (Exception e) {
            log.error("Failed to fetch GitLab repo for source={}", source.getId(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String supportedType() {
        return "GITLAB";
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> parseConfig(String json) {
        if (json == null) return Map.of();
        try { return objectMapper.readValue(json, Map.class); }
        catch (Exception e) { return Map.of(); }
    }

    private String getProjectName(String baseUrl, String token, String projectId) throws Exception {
        String json = doGet(baseUrl + "/api/v4/projects/" + projectId, token);
        JsonNode root = objectMapper.readTree(json);
        return root.get("path_with_namespace").asText();
    }

    private void traverse(String baseUrl, String token, String projectId,
                          String branch, String path, String repoName,
                          UUID sourceId, List<Document> docs) throws Exception {
        String encodedPath = path.isEmpty() ? "" : "&path=" + java.net.URLEncoder.encode(path, StandardCharsets.UTF_8);
        String url = baseUrl + "/api/v4/projects/" + projectId
                + "/repository/tree?per_page=100&ref=" + java.net.URLEncoder.encode(branch, StandardCharsets.UTF_8)
                + encodedPath;
        String json = doGet(url, token);
        JsonNode items = objectMapper.readTree(json);

        for (var item : items) {
            String name = item.get("name").asText();
            String type = item.get("type").asText();
            if ("tree".equals(type)) {
                if (EXCLUDED_DIRS.contains(name)) continue;
                traverse(baseUrl, token, projectId, branch,
                        item.get("path").asText(), repoName, sourceId, docs);
            } else if ("blob".equals(type)) {
                if (!isAllowed(name)) continue;
                String fileUrl = baseUrl + "/api/v4/projects/" + projectId
                        + "/repository/files/" + java.net.URLEncoder.encode(item.get("path").asText(), StandardCharsets.UTF_8)
                        + "/raw?ref=" + java.net.URLEncoder.encode(branch, StandardCharsets.UTF_8);
                try {
                    String raw = doGet(fileUrl, token);
                    if (raw.length() > MAX_FILE_SIZE) continue;
                    String ext = extension(name);
                    docs.add(Document.builder()
                            .sourceId(sourceId)
                            .title(name)
                            .content(raw)
                            .filePath(item.get("path").asText())
                            .fileType("source")
                            .language(EXT_TO_LANG.getOrDefault(ext, ext))
                            .repository(repoName)
                            .build());
                } catch (Exception e) {
                    log.warn("Skipping {} (size or encoding)", item.get("path").asText());
                }
            }
        }
    }

    private String doGet(String url, String token) throws Exception {
        var request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .header("PRIVATE-TOKEN", token)
                .header("Accept", "application/json")
                .GET()
                .build();
        var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            // Raw file endpoint returns text, not JSON
            if (response.headers().firstValue("content-type").orElse("")
                    .contains("application/json")) {
                throw new RuntimeException("GitLab API error: " + response.statusCode() + " " + response.body());
            }
        }
        return response.body();
    }

    private boolean isAllowed(String name) {
        for (String ext : ALLOWED_EXTENSIONS) {
            if (name.endsWith(ext)) return true;
        }
        return false;
    }

    private String extension(String name) {
        int dot = name.lastIndexOf('.');
        return dot >= 0 ? name.substring(dot).toLowerCase() : "";
    }
}
