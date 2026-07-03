package com.eka.ingestion.application.service;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.DocumentChunk;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Dispatches to the appropriate splitter based on the document's file type
 * and language.
 *
 * Routing rules (spec §8.2):
 *   - Java / Kotlin / TypeScript / Python / Go → CodeAwareSplitter
 *   - Markdown / Confluence HTML / plain text → HeadingAwareSplitter
 *   - Everything else → RecursiveChar fallback (512-token / 64-token overlap)
 */
@Service
@RequiredArgsConstructor
public class ChunkingService {

    private static final int CHUNK_SIZE = 2048;  // ~512 tokens × 4
    private static final int OVERLAP    = 256;   // ~64 tokens × 4

    private static final Set<String> CODE_LANGUAGES =
            Set.of("java", "kotlin", "typescript", "javascript", "python", "go", "scala", "rust");

    private static final Set<String> MARKDOWN_FILE_TYPES =
            Set.of("md", "markdown", "txt", "html", "htm", "confluence");

    private final CodeAwareSplitter    codeAwareSplitter;
    private final HeadingAwareSplitter headingAwareSplitter;

    public List<DocumentChunk> chunk(Document document) {
        String lang     = document.getLanguage();
        String fileType = document.getFileType();

        // 1. Code-aware splitting for known programming languages
        if (lang != null && CODE_LANGUAGES.contains(lang.toLowerCase())
                && codeAwareSplitter.supports(lang)) {
            return codeAwareSplitter.split(document.getContent(), lang);
        }

        // 2. Heading-aware splitting for Markdown / Confluence / plain text
        if (isMarkdownLike(fileType, lang)) {
            String text = document.getTitle() != null
                    ? "# " + document.getTitle() + "\n\n" + document.getContent()
                    : document.getContent();
            return headingAwareSplitter.split(text);
        }

        // 3. Recursive character fallback (PDF / Word / Jira / unknown)
        String text = document.getTitle() != null
                ? document.getTitle() + "\n\n" + document.getContent()
                : document.getContent();
        return splitRecursive(text);
    }

    /** Character-based sliding window — used as a fallback for all other types. */
    public List<DocumentChunk> chunk(String text) {
        return splitRecursive(text);
    }

    // -------------------------------------------------------------------------

    private boolean isMarkdownLike(String fileType, String lang) {
        if (fileType != null && MARKDOWN_FILE_TYPES.contains(fileType.toLowerCase())) return true;
        if (lang != null && (lang.equalsIgnoreCase("markdown")
                || lang.equalsIgnoreCase("confluence"))) return true;
        return false;
    }

    private List<DocumentChunk> splitRecursive(String text) {
        List<DocumentChunk> chunks = new ArrayList<>();
        int start = 0;
        int index = 0;
        while (start < text.length()) {
            int end = Math.min(start + CHUNK_SIZE, text.length());
            chunks.add(DocumentChunk.builder()
                    .content(text.substring(start, end))
                    .chunkIndex(index++)
                    .build());
            start += CHUNK_SIZE - OVERLAP;
        }
        return chunks;
    }
}
