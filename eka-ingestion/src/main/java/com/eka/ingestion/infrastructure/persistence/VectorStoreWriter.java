package com.eka.ingestion.infrastructure.persistence;

import com.eka.common.domain.model.DocumentChunk;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class VectorStoreWriter {

    private final EntityManager entityManager;

    /**
     * Upserts chunks into document_chunks.
     *
     * Uses a native INSERT … ON CONFLICT (id) DO UPDATE so that re-ingesting
     * the same chunk (same UUID derived from content hash) refreshes the
     * embedding and metadata rather than throwing a constraint violation.
     * This is safe to call on both first ingestion and re-sync runs.
     */
    @Transactional
    public void upsert(List<DocumentChunk> chunks) {
        for (DocumentChunk chunk : chunks) {
            entityManager.createNativeQuery("""
                    INSERT INTO document_chunks
                        (id, document_id, content, embedding, chunk_index,
                         repository, branch, file_path, language, section,
                         api_name, team_name, service, version, owner, tags, created_at)
                    VALUES
                        (:id, :documentId, :content, :embedding::vector, :chunkIndex,
                         :repository, :branch, :filePath, :language, :section,
                         :apiName, :teamName, :service, :version, :owner, :tags, now())
                    ON CONFLICT (id) DO UPDATE SET
                        content    = EXCLUDED.content,
                        embedding  = EXCLUDED.embedding,
                        chunk_index = EXCLUDED.chunk_index,
                        repository = EXCLUDED.repository,
                        branch     = EXCLUDED.branch,
                        file_path  = EXCLUDED.file_path,
                        language   = EXCLUDED.language,
                        section    = EXCLUDED.section,
                        api_name   = EXCLUDED.api_name,
                        team_name  = EXCLUDED.team_name,
                        service    = EXCLUDED.service,
                        version    = EXCLUDED.version,
                        owner      = EXCLUDED.owner,
                        tags       = EXCLUDED.tags
                    """)
                    .setParameter("id", chunk.getId())
                    .setParameter("documentId", chunk.getDocumentId())
                    .setParameter("content", chunk.getContent())
                    .setParameter("embedding", embeddingToString(chunk.getEmbedding()))
                    .setParameter("chunkIndex", chunk.getChunkIndex())
                    .setParameter("repository", chunk.getRepository())
                    .setParameter("branch", chunk.getBranch())
                    .setParameter("filePath", chunk.getFilePath())
                    .setParameter("language", chunk.getLanguage())
                    .setParameter("section", chunk.getSection())
                    .setParameter("apiName", chunk.getApiName())
                    .setParameter("teamName", chunk.getTeamName())
                    .setParameter("service", chunk.getService())
                    .setParameter("version", chunk.getVersion())
                    .setParameter("owner", chunk.getOwner())
                    .setParameter("tags", chunk.getTags())
                    .executeUpdate();
        }
    }

    private String embeddingToString(float[] embedding) {
        if (embedding == null) return null;
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < embedding.length; i++) {
            if (i > 0) sb.append(',');
            sb.append(embedding[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
