package com.eka.web.admin;

import com.eka.common.domain.model.Feedback;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/feedback")
@RequiredArgsConstructor
public class FeedbackAdminController {

    private final EntityManager entityManager;

    @GetMapping("/stats")
    public FeedbackStats stats(
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        var query = entityManager.createNativeQuery("""
                SELECT f.rating, COUNT(*) as cnt
                FROM feedback f
                WHERE (:from IS NULL OR f.created_at >= :from)
                  AND (:to   IS NULL OR f.created_at <= :to)
                GROUP BY f.rating
                ORDER BY f.rating
                """);
        query.setParameter("from", from);
        query.setParameter("to", to);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.getResultList();
        long total = 0;
        double sum = 0;
        var ratingCounts = new java.util.LinkedHashMap<Integer, Long>();
        for (var row : rows) {
            int rating = ((Number) row[0]).intValue();
            long count = ((Number) row[1]).longValue();
            ratingCounts.put(rating, count);
            total += count;
            sum += rating * count;
        }
        double avg = total > 0 ? sum / total : 0.0;
        return new FeedbackStats(ratingCounts, avg, total);
    }

    public record FeedbackStats(Map<Integer, Long> ratingCounts, double averageRating, long totalCount) {}
}
