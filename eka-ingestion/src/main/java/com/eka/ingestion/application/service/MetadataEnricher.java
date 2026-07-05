package com.eka.ingestion.application.service;

import com.eka.common.domain.model.Document;
import com.eka.common.domain.model.DocumentChunk;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class MetadataEnricher {

    public List<DocumentChunk> enrich(List<DocumentChunk> chunks, Document document) {
        chunks.forEach(chunk -> {
            chunk.setDocumentId(document.getId());
            chunk.setFilePath(document.getFilePath());
            chunk.setLanguage(document.getLanguage());
            if (document.getRepository() != null) chunk.setRepository(document.getRepository());
            if (document.getApiName() != null) chunk.setApiName(document.getApiName());
            if (document.getTeamName() != null) chunk.setTeamName(document.getTeamName());
        });
        return chunks;
    }
}
