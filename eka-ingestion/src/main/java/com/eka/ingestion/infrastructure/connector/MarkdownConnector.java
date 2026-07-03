package com.eka.ingestion.infrastructure.connector;

import com.eka.common.domain.enums.IngestionStatus;
import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.Source;
import com.eka.ingestion.domain.port.Connector;
// ponytail: flexmark available for HTML→MD conversion when needed
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

@Component
@Slf4j
public class MarkdownConnector implements Connector {

    @Override
    public List<Document> fetch(Source source) {
        try {
            String content;
            String filePath = source.getUrl();

            if (filePath != null && (filePath.startsWith("http://") || filePath.startsWith("https://"))) {
                content = fetchUrl(filePath);
            } else if (filePath != null) {
                content = Files.readString(Path.of(filePath));
            } else {
                return Collections.emptyList();
            }

            // ponytail: simple extraction, no frontmatter parsing
            return List.of(Document.builder()
                    .sourceId(source.getId())
                    .title(extractTitle(content))
                    .filePath(filePath)
                    .fileType("markdown")
                    .content(content)
                    .ingestionStatus(IngestionStatus.PENDING)
                    .build());
        } catch (IOException | InterruptedException e) {
            log.error("Failed to fetch markdown from source={}", source.getId(), e);
            return Collections.emptyList();
        }
    }

    @Override
    public String supportedType() {
        return "MARKDOWN";
    }

    private String fetchUrl(String url) throws IOException, InterruptedException {
        var client = HttpClient.newHttpClient();
        var request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .GET()
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    private String extractTitle(String content) {
        return content.lines()
                .filter(l -> l.startsWith("# "))
                .findFirst()
                .map(l -> l.substring(2).trim())
                .orElse("Untitled");
    }
}
