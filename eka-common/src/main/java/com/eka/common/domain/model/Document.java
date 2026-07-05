package com.eka.common.domain.model;

import com.eka.common.domain.enums.IngestionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "documents")
@Getter @Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "source_id")
    private UUID sourceId;

    private String title;

    @Column(name = "file_path")
    private String filePath;

    @Column(name = "file_type")
    private String fileType;

    private String language;

    private String repository;

    @Column(name = "api_name")
    private String apiName;

    @Column(name = "team_name")
    private String teamName;

    @Column(columnDefinition = "text")
    private String content;

    @Column(name = "content_hash", unique = true)
    private String contentHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "ingestion_status")
    private IngestionStatus ingestionStatus;

    @Column(name = "ingested_at")
    private Instant ingestedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (createdAt == null) createdAt = Instant.now();
        if (ingestionStatus == null) ingestionStatus = IngestionStatus.PENDING;
    }
}
