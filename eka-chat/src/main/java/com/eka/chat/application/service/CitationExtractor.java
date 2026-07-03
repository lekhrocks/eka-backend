package com.eka.chat.application.service;

import com.eka.common.application.dto.ChunkResult;
import com.eka.common.application.dto.Citation;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extracts citations from an LLM answer by parsing inline reference markers
 * ([1], [2], …) and mapping them back to the source chunks that were numbered
 * in ContextBuilder's context block.
 *
 * Workflow:
 *   1. ContextBuilder formats chunks as "[1] filePath\ncontent\n\n[2] …"
 *   2. LLM answers with references like "The invoice is created in [1]."
 *   3. CitationExtractor scans the answer for "[N]" patterns and returns
 *      only the chunks that were actually cited — not the full retrieved set.
 *
 * If no inline references are found the extractor falls back to returning
 * citations for all provided chunks (pre-existing behaviour), so callers
 * never receive an empty citation list for a non-empty answer.
 */
@Component
public class CitationExtractor {

    // Matches [1], [2], [12], etc.  Captures the numeric index.
    private static final Pattern REF_PATTERN = Pattern.compile("\\[(\\d+)]");

    /**
     * @param answer  The full LLM response text
     * @param chunks  Ordered list of retrieved chunks (index 0 → "[1]" in the prompt)
     * @return        De-duplicated citations in reference order
     */
    public List<Citation> extract(String answer, List<ChunkResult> chunks) {
        if (answer == null || answer.isBlank() || chunks == null || chunks.isEmpty()) {
            return List.of();
        }

        // Collect referenced indices (1-based, as used in ContextBuilder labels)
        Map<Integer, ChunkResult> cited = new LinkedHashMap<>();
        Matcher m = REF_PATTERN.matcher(answer);
        while (m.find()) {
            int ref = Integer.parseInt(m.group(1));
            int idx = ref - 1;                          // convert to 0-based
            if (idx >= 0 && idx < chunks.size()) {
                cited.put(ref, chunks.get(idx));
            }
        }

        // Fall back to all chunks if the LLM cited nothing explicitly
        if (cited.isEmpty()) {
            return allCitations(chunks);
        }

        List<Citation> citations = new ArrayList<>();
        for (Map.Entry<Integer, ChunkResult> entry : cited.entrySet()) {
            citations.add(toCitation(entry.getValue()));
        }
        return citations;
    }

    private List<Citation> allCitations(List<ChunkResult> chunks) {
        return chunks.stream().map(this::toCitation).toList();
    }

    private Citation toCitation(ChunkResult c) {
        String filePath   = c.metadata().getOrDefault("filePath", "");
        String repository = c.metadata().getOrDefault("repository", "");
        // Derive a human-readable title from the last path segment
        String title = filePath.isBlank() ? "unknown"
                : filePath.substring(filePath.lastIndexOf('/') + 1);
        // Snippet: first 200 chars of the chunk content
        String snippet = c.content().substring(0, Math.min(c.content().length(), 200));
        return new Citation(c.chunkId(), title, filePath, repository, snippet, "");
    }
}
