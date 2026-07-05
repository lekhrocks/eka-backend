package com.eka.retrieval.infrastructure.ai;

import com.eka.common.application.dto.ChunkResult;
import com.eka.common.domain.port.RerankingPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
@Slf4j
public class CohereRerankingAdapter implements RerankingPort {

    private final String apiKey;
    private final String model;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final ObjectMapper objectMapper = new ObjectMapper();

    public CohereRerankingAdapter(
            @Value("${eka.cohere.api-key:}") String apiKey,
            @Value("${eka.cohere.rerank-model:rerank-english-v3.0}") String model) {
        this.apiKey = apiKey;
        this.model = model;
    }

    @Override
    public List<ChunkResult> rerank(String query, List<ChunkResult> candidates, int topK) {
        if (apiKey.isEmpty() || candidates.isEmpty()) return candidates;
        try {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", model);
            body.put("query", query);
            body.put("top_n", Math.min(topK, candidates.size()));
            body.put("documents", candidates.stream().map(c -> Map.of("text", c.content())).toList());

            String json = objectMapper.writeValueAsString(body);
            var request = HttpRequest.newBuilder()
                    .uri(URI.create("https://api.cohere.com/v2/rerank"))
                    .header("Authorization", "Bearer " + apiKey)
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(10))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();

            var response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            var root = objectMapper.readTree(response.body());
            var results = root.get("results");

            List<ChunkResult> reranked = new ArrayList<>();
            if (results != null) {
                for (var r : results) {
                    int index = r.get("index").asInt();
                    double score = r.get("relevance_score").asDouble();
                    var original = candidates.get(index);
                    reranked.add(new ChunkResult(
                            original.chunkId(), original.content(),
                            score, original.metadata()));
                }
            }
            return reranked;
        } catch (Exception e) {
            log.warn("Cohere reranking failed, returning original candidates", e);
            return candidates;
        }
    }
}
