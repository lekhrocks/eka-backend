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

    /** Batch upsert all chunks in a single multi-row INSERT. */
    @Transactional
    public void upsert(List<DocumentChunk> chunks) {
        if (chunks.isEmpty()) return;

        StringBuilder sql = new StringBuilder("""
                INSERT INTO document_chunks
                    (id, document_id, content, embedding, chunk_index,
                     repository, branch, file_path, language, section,
                     api_name, team_name, service, version, owner, tags, created_at)
                VALUES
                """);

        var query = entityManager.createNativeQuery(sql.toString());
        for (int i = 0; i < chunks.size(); i++) {
            DocumentChunk chunk = chunks.get(i);
            query.setParameter("id_" + i, chunk.getId());
            query.setParameter("documentId_" + i, chunk.getDocumentId());
            query.setParameter("content_" + i, chunk.getContent());
            query.setParameter("embedding_" + i, embeddingToString(chunk.getEmbedding()));
            query.setParameter("chunkIndex_" + i, chunk.getChunkIndex());
            query.setParameter("repository_" + i, chunk.getRepository());
            query.setParameter("branch_" + i, chunk.getBranch());
            query.setParameter("filePath_" + i, chunk.getFilePath());
            query.setParameter("language_" + i, chunk.getLanguage());
            query.setParameter("section_" + i, chunk.getSection());
            query.setParameter("apiName_" + i, chunk.getApiName());
            query.setParameter("teamName_" + i, chunk.getTeamName());
            query.setParameter("service_" + i, chunk.getService());
            query.setParameter("version_" + i, chunk.getVersion());
            query.setParameter("owner_" + i, chunk.getOwner());
            query.setParameter("tags_" + i, chunk.getTags());
            sql.append("(")
                .append(":id_").append(i).append(", :documentId_").append(i).append(", :content_").append(i)
                .append(", :embedding_").append(i).append("::vector, :chunkIndex_").append(i)
                .append(", :repository_").append(i).append(", :branch_").append(i)
                .append(", :filePath_").append(i).append(", :language_").append(i)
                .append(", :section_").append(i).append(", :apiName_").append(i)
                .append(", :teamName_").append(i).append(", :service_").append(i)
                .append(", :version_").append(i).append(", :owner_").append(i)
                .append(", :tags_").append(i).append(", now())");
            if (i < chunks.size() - 1) sql.append(",");
        }

        sql.append("""
                ON CONFLICT (id) DO UPDATE SET
                    content    = EXCLUDED.content, embedding  = EXCLUDED.embedding,
                    chunk_index = EXCLUDED.chunk_index, repository = EXCLUDED.repository,
                    branch     = EXCLUDED.branch, file_path  = EXCLUDED.file_path,
                    language   = EXCLUDED.language, section    = EXCLUDED.section,
                    api_name   = EXCLUDED.api_name, team_name  = EXCLUDED.team_name,
                    service    = EXCLUDED.service, version    = EXCLUDED.version,
                    owner      = EXCLUDED.owner, tags       = EXCLUDED.tags
                """);

        entityManager.createNativeQuery(sql.toString()).executeUpdate();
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
