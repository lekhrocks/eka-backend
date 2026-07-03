package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.kohsuke.github.GHContent;
import org.kohsuke.github.GitHub;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class GitHubConnector implements Connector {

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

    @Override
    public List<Document> fetch(Source source) {
        try {
            var config = parseConfig(source.getConfig());
            String repoName = config.get("repository");
            if (repoName == null) {
                log.warn("No repository in config for source={}", source.getId());
                return Collections.emptyList();
            }
            String branch = config.getOrDefault("branch", "main");
            String token = config.get("token");

            GitHub github = token != null ? GitHub.connectUsingOAuth(token) : GitHub.connect();
            var ghRepo = github.getRepository(repoName);
            var contents = ghRepo.getDirectoryContent("", branch);
            List<Document> docs = new ArrayList<>();
            traverse(contents, ghRepo, branch, source.getId(), docs);
            return docs;
        } catch (IOException e) {
            log.error("Failed to fetch GitHub repo for source={}", source.getId(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String supportedType() {
        return "GITHUB";
    }

    @SuppressWarnings("unchecked")
    private Map<String, String> parseConfig(String configJson) {
        if (configJson == null) return Map.of();
        try {
            return objectMapper.readValue(configJson, Map.class);
        } catch (Exception e) {
            return Map.of();
        }
    }

    private void traverse(List<GHContent> contents,
                          org.kohsuke.github.GHRepository repo,
                          String branch, UUID sourceId,
                          List<Document> docs) throws IOException {
        for (var content : contents) {
            if (content.isDirectory()) {
                if (EXCLUDED_DIRS.contains(content.getName())) continue;
                var subContents = repo.getDirectoryContent(content.getPath(), branch);
                traverse(subContents, repo, branch, sourceId, docs);
            } else {
                if (!isAllowed(content.getName())) continue;
                if (content.getSize() > MAX_FILE_SIZE) continue;
                try (var in = content.read()) {
                    String raw = new String(in.readAllBytes());
                    String ext = extension(content.getName());
                    docs.add(Document.builder()
                            .sourceId(sourceId)
                            .title(content.getName())
                            .content(raw)
                            .filePath(content.getPath())
                            .fileType("source")
                            .language(EXT_TO_LANG.getOrDefault(ext, ext))
                            .repository(repo.getFullName())
                            .build());
                } catch (IOException e) {
                    log.warn("Skipping {} (size or encoding issue)", content.getPath());
                }
            }
        }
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
