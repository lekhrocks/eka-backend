package com.eka.ingestion.application.service;

import com.eka.common.domain.model.DocumentChunk;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Splits Markdown and Confluence content into chunks at heading boundaries.
 *
 * Strategy:
 *  - Splits on ATX headings (# H1, ## H2, ### H3) to produce one chunk
 *    per section, preserving the heading text as a label.
 *  - Chunks that exceed MAX_CHARS are further split with a character-based
 *    sliding window (CHUNK_SIZE with OVERLAP).
 *  - Resulting chunks store the section heading in {@code chunkIndex} order
 *    and the heading text is prepended to the content so it is searchable.
 *
 * Spec reference: IMPLEMENTATION.md §8.2 — HeadingAwareSplitter,
 *   ~400 token target with 50-token overlap.
 */
@Component
public class HeadingAwareSplitter {

    // ~400 tokens × 4 chars/token
    private static final int MAX_CHARS  = 1600;
    private static final int CHUNK_SIZE = 1600;
    // ~50 tokens × 4 chars/token
    private static final int OVERLAP    = 200;

    // Matches ATX headings: #, ##, ###, ####
    private static final Pattern HEADING_PATTERN =
            Pattern.compile("^(#{1,4})\\s+(.+)$", Pattern.MULTILINE);

    public List<DocumentChunk> split(String content) {
        if (content == null || content.isBlank()) return List.of();

        List<Section> sections = extractSections(content);
        List<DocumentChunk> chunks = new ArrayList<>();
        int index = 0;

        for (Section section : sections) {
            String text = section.heading.isBlank()
                    ? section.body
                    : section.heading + "\n\n" + section.body;

            if (text.length() <= MAX_CHARS) {
                chunks.add(DocumentChunk.builder()
                        .content(text.strip())
                        .chunkIndex(index++)
                        .section(section.heading)
                        .build());
            } else {
                // Slide over oversized sections
                int start = 0;
                while (start < text.length()) {
                    int end = Math.min(start + CHUNK_SIZE, text.length());
                    chunks.add(DocumentChunk.builder()
                            .content(text.substring(start, end).strip())
                            .chunkIndex(index++)
                            .section(section.heading)
                            .build());
                    start += CHUNK_SIZE - OVERLAP;
                }
            }
        }
        return chunks;
    }

    // -------------------------------------------------------------------------

    private List<Section> extractSections(String content) {
        List<Section> sections = new ArrayList<>();
        Matcher m = HEADING_PATTERN.matcher(content);

        int prevEnd   = 0;
        String prevHeading = "";

        while (m.find()) {
            // Body of the previous section ends just before this heading
            String body = content.substring(prevEnd, m.start()).strip();
            if (!body.isEmpty() || !prevHeading.isEmpty()) {
                sections.add(new Section(prevHeading, body));
            }
            prevHeading = m.group(2).strip();
            prevEnd     = m.end();
        }

        // Last section
        String lastBody = content.substring(prevEnd).strip();
        if (!lastBody.isEmpty() || !prevHeading.isEmpty()) {
            sections.add(new Section(prevHeading, lastBody));
        }

        // If no headings found, treat the whole document as one section
        if (sections.isEmpty()) {
            sections.add(new Section("", content.strip()));
        }

        return sections;
    }

    private record Section(String heading, String body) {}
}
