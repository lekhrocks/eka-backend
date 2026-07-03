package com.eka.test.unit.retrieval;

import com.eka.retrieval.application.service.MetadataFilterBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MetadataFilterBuilderTest {

    @Test
    void emptyBuilderShouldReturnEmptySql() {
        var fb = new MetadataFilterBuilder.Builder().build();
        assertTrue(fb.isEmpty());
        assertEquals("", fb.sql());
    }

    @Test
    void builderWithRepositoryShouldGenerateSql() {
        var fb = new MetadataFilterBuilder.Builder()
                .repository("my-repo")
                .build();

        assertFalse(fb.isEmpty());
        assertTrue(fb.sql().contains("repository = ?"));
        assertEquals("my-repo", fb.params().get(0));
    }

    @Test
    void builderWithRepositoryAndLanguageShouldGenerateAndConditions() {
        var fb = new MetadataFilterBuilder.Builder()
                .repository("my-repo")
                .language("java")
                .build();

        String sql = fb.sql();
        assertTrue(sql.contains("AND"));
        assertTrue(sql.contains("repository = ?"));
        assertTrue(sql.contains("language = ?"));
        assertEquals(2, fb.params().size());
    }

    @Test
    void builderWithTagsShouldIncludeTagsClause() {
        var fb = new MetadataFilterBuilder.Builder()
                .tags(List.of("tag1", "tag2"))
                .build();

        assertTrue(fb.sql().contains("tags @>"));
        assertEquals(1, fb.params().size());
    }

    @Test
    void builderWithFileTypeShouldUseIlike() {
        var fb = new MetadataFilterBuilder.Builder()
                .fileType(".md")
                .build();

        assertTrue(fb.sql().contains("ILIKE"));
    }

    @Test
    void builderWithBranchAndSectionShouldIncludeBoth() {
        var fb = new MetadataFilterBuilder.Builder()
                .branch("main")
                .section("introduction")
                .build();

        assertEquals(2, fb.params().size());
        assertTrue(fb.sql().contains("branch = ?"));
        assertTrue(fb.sql().contains("section = ?"));
    }
}
