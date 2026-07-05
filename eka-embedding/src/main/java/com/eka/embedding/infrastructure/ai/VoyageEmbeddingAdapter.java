package com.eka.embedding.infrastructure.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
@ConditionalOnProperty(value = "eka.embedding.provider", havingValue = "voyage")
@Slf4j
public class VoyageEmbeddingAdapter {

    private final String apiKey;
    private final String model;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public VoyageEmbeddingAdapter(
            @Value("${eka.voyage.api-key:}") String apiKey,
            @Value("${eka.voyage.model:voyage-3-large}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    public Mono<float[]> embed(String text) {
        if (apiKey.isEmpty()) {
            log.warn("Voyage API key not configured");
            return Mono.just(new float[0]);
        }
        return Mono.fromCallable(() -> callVoyageSingle(text));
    }

    public Mono<List<float[]>> embedAll(List<String> texts) {
        if (apiKey.isEmpty()) {
            log.warn("Voyage API key not configured");
            return Mono.just(texts.stream().map(t -> new float[0]).toList());
        }
        return Mono.fromCallable(() -> callVoyageBatch(texts));
    }

    private float[] callVoyageSingle(String text) throws Exception {
        JsonNode root = callVoyageApi(Map.of("input", text, "model", model));
        return parseFloatArray(root.get("data").get(0).get("embedding"));
    }

    private List<float[]> callVoyageBatch(List<String> texts) throws Exception {
        JsonNode root = callVoyageApi(Map.of("input", texts, "model", model));
        JsonNode data = root.get("data");
        List<float[]> results = new ArrayList<>();
        if (data != null) {
            for (var elem : data) {
                results.add(parseFloatArray(elem.get("embedding")));
            }
        }
        return results;
    }

    private JsonNode callVoyageApi(Map<String, Object> body) throws Exception {
        String json = objectMapper.writeValueAsString(body);
        var request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.voyageai.com/v1/embeddings"))
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();
        var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        return objectMapper.readTree(response.body());
    }

    private static float[] parseFloatArray(JsonNode arr) {
        float[] result = new float[arr.size()];
        for (int i = 0; i < arr.size(); i++) {
            result[i] = (float) arr.get(i).asDouble();
        }
        return result;
    }
}
