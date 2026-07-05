package com.eka.web.search;

import com.eka.auth.infrastructure.persistence.UserRepository;
import com.eka.chat.infrastructure.cache.SearchCacheService;
import com.eka.common.application.dto.ChunkResult;
import com.eka.common.application.dto.SearchResult;
import com.eka.common.domain.model.User;
import com.eka.common.domain.port.EmbeddingPort;
import com.eka.retrieval.application.service.MetadataFilterBuilder;
import com.eka.retrieval.application.service.RetrievalService;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.security.Principal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class SearchController {

    private final RetrievalService retrievalService;
    private final SearchCacheService searchCacheService;
    private final EmbeddingPort embeddingService;
    private final UserRepository userRepository;
    private final MeterRegistry meterRegistry;

    @Value("${eka.multi-tenant.enabled:false}")
    private boolean multiTenantEnabled;

    private Counter searchCounter;

    @PostConstruct
    void init() {
        searchCounter = Counter.builder("eka.search.requests")
                .description("Total search requests")
                .register(meterRegistry);
    }

    @GetMapping
    public Mono<SearchResult> search(
            @RequestParam String q,
            @RequestParam(defaultValue = "0")      int    page,
            @RequestParam(defaultValue = "10")     int    size,
            @RequestParam(defaultValue = "hybrid") String mode,
            @RequestParam(required = false) String       repo,
            @RequestParam(required = false) String       language,
            @RequestParam(required = false) String       branch,
            @RequestParam(required = false) String       section,
            @RequestParam(required = false) String       fileType,
            @RequestParam(required = false) List<String> tags,
            @RequestParam(defaultValue = "false") boolean groupByDocument,
            Principal principal) {

        searchCounter.increment();

        String teamName = resolveTeamName(principal);

        MetadataFilterBuilder filters = new MetadataFilterBuilder.Builder()
                .repository(repo)
                .language(language)
                .branch(branch)
                .section(section)
                .fileType(fileType)
                .tags(tags)
                .teamName(teamName)
                .build();

        String cacheKey = q + "|" + mode + "|"
                + (repo != null ? repo : "") + "|"
                + (language != null ? language : "") + "|"
                + (branch != null ? branch : "") + "|"
                + (section != null ? section : "") + "|"
                + (fileType != null ? fileType : "") + "|"
                + (tags != null ? String.join(",", tags) : "")
                + "|groupBy=" + groupByDocument
                + "|team=" + (teamName != null ? teamName : "");

        return Mono.fromCallable(() -> searchCacheService.get(cacheKey, mode, size, SearchResult.class))
                .subscribeOn(Schedulers.boundedElastic())
                .flatMap(cached -> cached.isPresent()
                        ? Mono.just(cached.get())
                        : buildResult(q, mode, size, page, filters, cacheKey, groupByDocument));
    }

    private Mono<SearchResult> buildResult(String q, String mode, int size, int page,
                                            MetadataFilterBuilder filters, String cacheKey,
                                            boolean groupByDocument) {
        Mono<List<ChunkResult>> results =
                "semantic".equals(mode)
                        ? retrievalService.retrieve(q, size)
                        : retrievalService.retrieveHybrid(q, size, filters);

        return results.map(list -> {
            var grouped = groupByDocument ? groupByFile(list) : list;
            var result = new SearchResult(grouped, grouped.size(), page);
            // ponytail: cache write + embedding store are fire-and-forget, non-fatal
            Mono.fromRunnable(() -> {
                searchCacheService.set(cacheKey, mode, size, result);
                if (result.results() != null && !result.results().isEmpty()) {
                    embeddingService.embed(q)
                            .doOnNext(v -> searchCacheService.storeEmbedding(q, v))
                            .subscribe();
                }
            }).subscribeOn(Schedulers.boundedElastic()).subscribe();
            return result;
        });
    }

    private String resolveTeamName(Principal principal) {
        if (!multiTenantEnabled || principal == null || principal.getName() == null) return null;
        return userRepository.findById(UUID.fromString(principal.getName()))
                .map(User::getTeamName)
                .orElse(null);
    }

    /** Collapse chunk results by filePath — one result per document with max score. */
    private static List<ChunkResult> groupByFile(List<ChunkResult> chunks) {
        Map<String, ChunkResult> bestPerFile = new LinkedHashMap<>();
        for (var c : chunks) {
            String path = c.metadata().getOrDefault("filePath", "");
            if (path.isEmpty()) continue;
            var existing = bestPerFile.get(path);
            if (existing == null || c.score() > existing.score()) {
                bestPerFile.put(path, c);
            }
        }
        return List.copyOf(bestPerFile.values());
    }
}