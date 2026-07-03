package com.eka.web.search;

import com.eka.chat.infrastructure.cache.SearchCacheService;
import com.eka.common.application.dto.SearchResult;
import com.eka.retrieval.application.service.MetadataFilterBuilder;
import com.eka.retrieval.application.service.RetrievalService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.slf4j.MDC;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * GET /api/v1/search?q=…&repo=…&language=…&page=0&size=10
 *
 * Optional metadata filters: repo, language, branch, section, fileType, tags (comma-separated).
 * mode=hybrid (default) | semantic
 */
@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class SearchController {

    private final RetrievalService retrievalService;
    private final SearchCacheService searchCacheService;
    private final MeterRegistry meterRegistry;

    private Counter searchCounter;

    @PostConstruct
    void init() {
        searchCounter = Counter.builder("eka.search.requests")
                .description("Total search requests")
                .register(meterRegistry);
    }

    @GetMapping
    public SearchResult search(
            @RequestParam String q,
            @RequestParam(defaultValue = "0")      int    page,
            @RequestParam(defaultValue = "10")     int    size,
            @RequestParam(defaultValue = "hybrid") String mode,
            // metadata filters (all optional)
            @RequestParam(required = false) String       repo,
            @RequestParam(required = false) String       language,
            @RequestParam(required = false) String       branch,
            @RequestParam(required = false) String       section,
            @RequestParam(required = false) String       fileType,
            @RequestParam(required = false) List<String> tags) {

        searchCounter.increment();

        // Build filter fragment
        MetadataFilterBuilder filters = new MetadataFilterBuilder.Builder()
                .repository(repo)
                .language(language)
                .branch(branch)
                .section(section)
                .fileType(fileType)
                .tags(tags)
                .build();

        // Include filter key in cache so different filter combos don't collide
        String cacheKey = q + "|" + mode + "|" + (repo != null ? repo : "") + "|" + (language != null ? language : "");

        try {
            MDC.put("cacheHit", "false");
            var cached = searchCacheService.get(cacheKey, mode, size, SearchResult.class);
            if (cached.isPresent()) {
                MDC.put("cacheHit", "true");
                return cached.get();
            }

            var results = "semantic".equals(mode)
                    ? retrievalService.retrieve(q, size)
                    : retrievalService.retrieveHybrid(q, size, filters);

            var result = new SearchResult(results, results.size(), page);
            searchCacheService.set(cacheKey, mode, size, result);
            return result;
        } finally {
            MDC.remove("cacheHit");
        }
    }
}
