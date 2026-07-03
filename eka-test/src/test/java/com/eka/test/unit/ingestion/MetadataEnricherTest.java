package com.eka.test.unit.ingestion;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.DocumentChunk;
import com.eka.ingestion.application.service.MetadataEnricher;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetadataEnricherTest {

    private final MetadataEnricher enricher = new MetadataEnricher();

    @Test
    void enrichShouldSetDocumentFieldsOnChunks() {
        var docId = UUID.randomUUID();
        var doc = Document.builder()
                .id(docId)
                .filePath("/path/file.java")
                .language("java")
                .repository("my-repo")
                .apiName("test-api")
                .build();

        var chunk1 = DocumentChunk.builder().id(UUID.randomUUID()).content("chunk1").build();
        var chunk2 = DocumentChunk.builder().id(UUID.randomUUID()).content("chunk2").build();

        var enriched = enricher.enrich(List.of(chunk1, chunk2), doc);

        enriched.forEach(chunk -> {
            assertEquals(docId, chunk.getDocumentId());
            assertEquals("/path/file.java", chunk.getFilePath());
            assertEquals("java", chunk.getLanguage());
            assertEquals("my-repo", chunk.getRepository());
            assertEquals("test-api", chunk.getApiName());
        });
    }

    @Test
    void enrichWithNullRepositoryShouldNotSetRepository() {
        var doc = Document.builder()
                .id(UUID.randomUUID())
                .filePath("test.txt")
                .build();

        var chunk = DocumentChunk.builder().content("content").build();

        var enriched = enricher.enrich(List.of(chunk), doc);

        assertNull(enriched.get(0).getRepository());
    }

    @Test
    void enrichEmptyChunksShouldReturnEmpty() {
        var doc = Document.builder().id(UUID.randomUUID()).build();
        var result = enricher.enrich(List.of(), doc);
        assertTrue(result.isEmpty());
    }
}
