package com.eka.embedding.infrastructure.ai;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

@Component
@ConditionalOnProperty(value = "eka.embedding.provider", havingValue = "voyage")
@Slf4j
public class VoyageEmbeddingAdapter {

    private final String apiKey;
    private final HttpClient httpClient = HttpClient.newHttpClient();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public VoyageEmbeddingAdapter(@Value("${eka.voyage.api-key:}") String apiKey) {
        this.apiKey = apiKey;
    }

    public float[] embed(String text) {
        if (apiKey.isEmpty()) {
            log.warn("Voyage API key not configured");
            return new float[0];
        }
        try {
            Map<String, Object> body = Map.of("input", text, "model", "voyage-3-large");
            String json = objectMapper.writeValueAsString(body);
            var request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.voyageai.com/v1/embeddings"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            var root = objectMapper.readTree(response.body());
            var embedding = root.get("data").get(0).get("embedding");
            float[] result = new float[embedding.size()];
            for (int i = 0; i < embedding.size(); i++) {
                result[i] = (float) embedding.get(i).asDouble();
            }
            return result;
        } catch (Exception e) {
            log.error("Voyage embedding failed", e);
            return new float[0];
        }
    }
}
