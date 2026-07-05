package com.eka.ingestion.application.service;

import com.eka.common.domain.port.LlmPort;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/**
 * ponytail: regex-based image URL extraction + LLM vision description.
 * Only enabled when eka.multimodal.enabled=true. Images are downloaded, base64-encoded,
 * and sent to a vision-capable LLM provider for description.
 */
@Slf4j
@Component
@ConditionalOnProperty(value = "eka.multimodal.enabled", havingValue = "true")
@RequiredArgsConstructor
public class ImageAnalyzer {

    private static final Pattern IMG_PATTERN = Pattern.compile(
            "!\\[([^]]*)]\\(([^)]+)\\)|<img[^>]+src=\"([^\"]+)\"",
            Pattern.CASE_INSENSITIVE);
    private static final int MAX_IMAGE_SIZE = 5_242_880; // 5MB
    private static final List<String> ALLOWED_TYPES = List.of("image/png", "image/jpeg", "image/webp");

    private final LlmPort llmPort;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    @Value("${eka.multimodal.max-images-per-doc:5}")
    private int maxImagesPerDoc;

    /** Extract image URLs from markdown/HTML content and return AI-generated descriptions. */
    public String describeImages(String content, String baseUrl) {
        var matcher = IMG_PATTERN.matcher(content);
        StringBuilder descriptions = new StringBuilder();
        int count = 0;
        while (matcher.find() && count < maxImagesPerDoc) {
            String src = matcher.group(2) != null ? matcher.group(2) : matcher.group(3);
            if (src == null) continue;
            String resolvedUrl = src.startsWith("http") ? src : baseUrl + (src.startsWith("/") ? "" : "/") + src;
            try {
                String description = analyzeImage(resolvedUrl);
                if (!description.isBlank()) {
                    descriptions.append("\n[Image: ").append(description).append("]");
                }
            } catch (Exception e) {
                log.debug("Failed to analyze image {}: {}", resolvedUrl, e.getMessage());
            }
            count++;
        }
        return descriptions.toString();
    }

    private String analyzeImage(String imageUrl) throws Exception {
        var request = HttpRequest.newBuilder()
                .uri(URI.create(imageUrl))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        var response = httpClient.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200 || response.body().length > MAX_IMAGE_SIZE) {
            return "";
        }
        String contentType = response.headers().firstValue("Content-Type").orElse("");
        if (!ALLOWED_TYPES.contains(contentType)) return "";

        String b64 = Base64.getEncoder().encodeToString(response.body());
        // ponytail: inline data URI prompt for vision-capable LLM
        String prompt = "Describe this image concisely for a developer documentation index (max 2 sentences):\n"
                + "![image](data:" + contentType + ";base64," + b64 + ")";
        return Flux.from(llmPort.stream(
                "You are a technical documentation indexer. Describe images concisely.",
                prompt))
                .collectList()
                .blockOptional()
                .map(list -> String.join("", list))
                .orElse("");
    }
}