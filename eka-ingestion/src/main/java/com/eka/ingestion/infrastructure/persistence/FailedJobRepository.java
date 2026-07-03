package com.eka.ingestion.infrastructure.persistence;

import com.eka.common.domain.model.FailedJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface FailedJobRepository extends JpaRepository<FailedJob, UUID> {
}
