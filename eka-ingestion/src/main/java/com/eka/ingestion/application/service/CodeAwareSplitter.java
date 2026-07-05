package com.eka.ingestion.application.service;

import com.eka.common.domain.model.DocumentChunk;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class CodeAwareSplitter {

    private static final int MAX_CHUNK_SIZE = 2000;
    private static final int OVERLAP = 256;

    // ponytail: regex-based boundary detection — upgrade to tree-sitter if false-positive rate grows
    private static final Map<String, Pattern> FUNCTION_PATTERNS = Map.of(
            "java", Pattern.compile(
                    "(?m)^\\s*(public|private|protected|static|final|abstract|synchronized|native|sealed)\\s+.*\\(|" +
                    "^\\s*record\\s+\\w+|^\\s*(default|static)\\s+.*\\("),
            "typescript", Pattern.compile(
                    "(?m)^\\s*(export\\s+)?(function|const\\s+\\w+\\s*=\\s*(async\\s*)?\\(|" +
                    "async\\s+function|(public|private|protected|readonly|abstract|static)\\s+.*\\(|" +
                    "@\\w+|\\w+\\s*=\\s*\\([^)]*\\)\\s*=>|\\w+\\s*\\([^)]*\\)\\s*\\{)"),
            "javascript", Pattern.compile(
                    "(?m)^\\s*(function\\s+|const\\s+\\w+\\s*=\\s*(async\\s*)?\\(|" +
                    "async\\s+function|export\\s+(default\\s+)?(function|const)|" +
                    "\\w+\\s*=\\s*\\([^)]*\\)\\s*=>)"),
            "python", Pattern.compile(
                    "(?m)^\\s*(def\\s+|async\\s+def\\s+|class\\s+|" +
                    "@\\w+|\\w+\\s*=\\s*lambda\\s+)")
    );

    public boolean supports(String language) {
        return FUNCTION_PATTERNS.containsKey(language.toLowerCase());
    }

    public List<DocumentChunk> split(String content, String language) {
        Pattern pattern = FUNCTION_PATTERNS.get(language.toLowerCase());
        if (pattern == null) {
            return fallbackSplit(content);
        }

        Matcher matcher = pattern.matcher(content);
        List<int[]> boundaries = new ArrayList<>();
        while (matcher.find()) {
            boundaries.add(new int[]{matcher.start(), matcher.end()});
        }

        if (boundaries.isEmpty()) {
            return fallbackSplit(content);
        }

        List<DocumentChunk> chunks = new ArrayList<>();
        for (int i = 0; i < boundaries.size(); i++) {
            int start = boundaries.get(i)[0];
            int end = (i + 1 < boundaries.size()) ? boundaries.get(i + 1)[0] : content.length();
            String chunkContent = content.substring(start, end).trim();
            if (chunkContent.isEmpty()) continue;

            String section = extractSectionName(chunkContent, language);
            chunks.add(DocumentChunk.builder()
                    .content(chunkContent)
                    .chunkIndex(i)
                    .section(section)
                    .build());
        }

        return applyMaxSize(chunks);
    }

    private String extractSectionName(String chunkContent, String lang) {
        String firstLine = chunkContent.lines().findFirst().orElse("");
        // ponytail: simple first-significant-line extraction
        String trimmed = firstLine.trim();
        if (trimmed.length() > 80) trimmed = trimmed.substring(0, 80).trim() + "...";
        return trimmed;
    }

    private List<DocumentChunk> applyMaxSize(List<DocumentChunk> chunks) {
        List<DocumentChunk> result = new ArrayList<>();
        for (var chunk : chunks) {
            if (chunk.getContent().length() <= MAX_CHUNK_SIZE) {
                result.add(chunk);
            } else {
                int idx = 0;
                String text = chunk.getContent();
                int start = 0;
                while (start < text.length()) {
                    int end = Math.min(start + MAX_CHUNK_SIZE, text.length());
                    result.add(DocumentChunk.builder()
                            .content(text.substring(start, end))
                            .chunkIndex(chunk.getChunkIndex() * 1000 + idx++)
                            .section(chunk.getSection())
                            .build());
                    start += MAX_CHUNK_SIZE - OVERLAP;
                }
            }
        }
        return result;
    }

    private List<DocumentChunk> fallbackSplit(String text) {
        List<DocumentChunk> chunks = new ArrayList<>();
        int start = 0;
        int idx = 0;
        while (start < text.length()) {
            int end = Math.min(start + MAX_CHUNK_SIZE, text.length());
            chunks.add(DocumentChunk.builder()
                    .content(text.substring(start, end))
                    .chunkIndex(idx++)
                    .build());
            start += MAX_CHUNK_SIZE - OVERLAP;
        }
        return chunks;
    }
}
