package com.eka.embedding.application.service;

import com.eka.common.domain.port.EmbeddingPort;
import com.eka.embedding.infrastructure.ai.OpenAiEmbeddingAdapter;
import com.eka.embedding.infrastructure.ai.VoyageEmbeddingAdapter;
import com.eka.embedding.infrastructure.cache.EmbeddingCacheAdapter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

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
    public float[] embed(String text) {
        String sha256 = sha256(text);

        float[] cached = cacheAdapter.get(sha256).block();
        if (cached != null) {
            return cached;
        }

        float[] vector;
        if ("voyage".equals(provider) && voyageAdapter != null) {
            vector = voyageAdapter.embed(text);
        } else if (openAiAdapter != null) {
            vector = openAiAdapter.embed(text);
        } else {
            // ponytail: no embedding provider configured — return zeroed vector for local dev
            return new float[1536];
        }
        cacheAdapter.set(sha256, vector).subscribe();
        return vector;
    }

    // ponytail: stdlib SHA-256, no Guava dependency
    private static String sha256(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException(e);
        }
    }
}
