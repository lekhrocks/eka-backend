package com.eka.ingestion.infrastructure.persistence;

import com.eka.common.domain.model.Source;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SourceRepository extends JpaRepository<Source, UUID> {
}
