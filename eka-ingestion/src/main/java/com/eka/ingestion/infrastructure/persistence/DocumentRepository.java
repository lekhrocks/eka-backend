package com.eka.ingestion.infrastructure.persistence;

import com.eka.common.domain.model.Document;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.UUID;

public interface DocumentRepository extends JpaRepository<Document, UUID> {

    @Modifying
    @Query("UPDATE Document d SET d.ingestionStatus = 'DONE', d.ingestedAt = CURRENT_TIMESTAMP WHERE d.id = :id")
    void markDone(UUID id);
}
