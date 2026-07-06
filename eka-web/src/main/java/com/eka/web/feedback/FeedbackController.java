package com.eka.web.feedback;

import com.eka.chat.application.service.FeedbackCollector;
import com.eka.chat.infrastructure.persistence.FeedbackRepository;
import com.eka.common.domain.model.Feedback;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackRepository feedbackRepository;
    private final FeedbackCollector feedbackCollector;

    @PostMapping("/messages/{id}/feedback")
    public void submit(@PathVariable UUID id, @RequestBody FeedbackRequest request, Principal principal) {
        Feedback feedback = Feedback.builder()
                .messageId(id)
                .userId(UUID.fromString(principal.getName()))
                .rating(request.rating())
                .comment(request.comment())
                .build();
        feedbackRepository.save(feedback);
        if (request.query() != null) {
            feedbackCollector.recordSignal(request.query(), List.of(), request.rating(), null);
        }
    }

    public record FeedbackRequest(int rating, String comment, String query) {}
}
