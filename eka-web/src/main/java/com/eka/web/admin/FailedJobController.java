package com.eka.web.admin;

import com.eka.common.domain.model.FailedJob;
import com.eka.ingestion.infrastructure.kafka.producer.IngestionPublisher;
import com.eka.ingestion.infrastructure.persistence.FailedJobRepository;
import com.eka.ingestion.infrastructure.persistence.SourceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/admin/failed-jobs")
@RequiredArgsConstructor
public class FailedJobController {

    private final FailedJobRepository failedJobRepository;
    private final SourceRepository sourceRepository;
    private final IngestionPublisher ingestionPublisher;

    @GetMapping
    public List<FailedJob> list() {
        return failedJobRepository.findAll();
    }

    @PostMapping("/{id}/retry")
    public void retry(@PathVariable UUID id) {
        FailedJob job = failedJobRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Failed job not found: " + id));
        sourceRepository.findById(job.getSourceId()).ifPresent(source -> {
            ingestionPublisher.publish(source, "admin-retry");
            failedJobRepository.delete(job);
        });
    }
}
