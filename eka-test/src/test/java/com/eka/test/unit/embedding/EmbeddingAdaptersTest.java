package com.eka.test.unit.embedding;

import com.eka.embedding.infrastructure.ai.VoyageEmbeddingAdapter;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class EmbeddingAdaptersTest {
    @Test void voyageAdapterReturnsEmptyOnNoKey() {
        assertEquals(0, new VoyageEmbeddingAdapter("", "voyage-3-large").embed("test").block().length);
    }
}
