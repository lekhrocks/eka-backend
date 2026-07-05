package com.eka.embedding.application.service;

import com.eka.common.domain.port.EmbeddingPort;
import com.eka.common.util.Sha256Utils;
import com.eka.embedding.infrastructure.ai.OpenAiEmbeddingAdapter;
import com.eka.embedding.infrastructure.ai.VoyageEmbeddingAdapter;
import com.eka.embedding.infrastructure.cache.EmbeddingCacheAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;

@Service
@ConditionalOnMissingBean(EmbeddingPort.class)
public class EmbeddingService implements EmbeddingPort {

    private final EmbeddingCacheAdapter cacheAdapter;
    private OpenAiEmbeddingAdapter openAiAdapter;
    private VoyageEmbeddingAdapter voyageAdapter;
    private final String provider;

    public EmbeddingService(
            EmbeddingCacheAdapter cacheAdapter,
            @Value("${eka.embedding.provider:openai}") String provider) {
        this.cacheAdapter = cacheAdapter;
        this.openAiAdapter = null;
        this.voyageAdapter = null;
        this.provider = provider;
    }

    @Autowired(required = false)
    public void setOpenAiAdapter(OpenAiEmbeddingAdapter openAiAdapter) {
        this.openAiAdapter = openAiAdapter;
    }

    @Autowired(required = false)
    public void setVoyageAdapter(VoyageEmbeddingAdapter voyageAdapter) {
        this.voyageAdapter = voyageAdapter;
    }

    @Override
    public Mono<float[]> embed(String text) {
        String sha256 = Sha256Utils.sha256(text);
        return cacheAdapter.get(sha256)
                .switchIfEmpty(Mono.defer(() -> providerEmbed(text)
                        .flatMap(vector -> cacheAdapter.set(sha256, vector).thenReturn(vector))));
    }

    @Override
    public Mono<List<float[]>> embedAll(List<String> texts) {
        if (texts.isEmpty()) return Mono.just(List.of());
        // Check cache for each text, batch-embed only uncached texts
        List<String> hashes = texts.stream().map(Sha256Utils::sha256).toList();
        return Flux.fromIterable(hashes)
                .flatMap(h -> cacheAdapter.get(h).map(v -> new Object() { String hash = h; float[] vector = v; }))
                .collectList()
                .flatMap(cached -> {
                    // Map hash→cached vector
                    java.util.Map<String, float[]> cacheMap = new java.util.HashMap<>();
                    for (var c : cached) cacheMap.put(c.hash, c.vector);

                    List<String> uncachedTexts = new ArrayList<>();
                    List<Integer> uncachedIndices = new ArrayList<>();
                    for (int i = 0; i < texts.size(); i++) {
                        if (!cacheMap.containsKey(hashes.get(i))) {
                            uncachedTexts.add(texts.get(i));
                            uncachedIndices.add(i);
                        }
                    }

                    if (uncachedTexts.isEmpty()) {
                        // All cached — assemble in order
                        List<float[]> result = new ArrayList<>();
                        for (String h : hashes) result.add(cacheMap.get(h));
                        return Mono.just(result);
                    }

                    Mono<List<float[]>> fetchMono;
                    if ("voyage".equals(provider) && voyageAdapter != null) {
                        fetchMono = voyageAdapter.embedAll(uncachedTexts);
                    } else if (openAiAdapter != null) {
                        fetchMono = openAiAdapter.embedAll(uncachedTexts);
                    } else {
                        return Mono.error(new IllegalStateException("No embedding provider configured"));
                    }

                    return fetchMono.flatMap(vectors -> {
                        for (int j = 0; j < uncachedTexts.size(); j++) {
                            cacheAdapter.set(hashes.get(uncachedIndices.get(j)), vectors.get(j)).subscribe();
                        }
                        List<float[]> result = new ArrayList<>();
                        int uncachedIdx = 0;
                        for (int i = 0; i < texts.size(); i++) {
                            if (cacheMap.containsKey(hashes.get(i))) {
                                result.add(cacheMap.get(hashes.get(i)));
                            } else {
                                result.add(vectors.get(uncachedIdx++));
                            }
                        }
                        return Mono.just(result);
                    });
                });
    }

    private Mono<float[]> providerEmbed(String text) {
        if ("voyage".equals(provider) && voyageAdapter != null) {
            return voyageAdapter.embed(text);
        } else if (openAiAdapter != null) {
            return openAiAdapter.embed(text);
        }
        // ponytail: no embedding provider configured — error so callers degrade to FTS-only
        return Mono.error(new IllegalStateException("No embedding provider configured"));
    }

}
