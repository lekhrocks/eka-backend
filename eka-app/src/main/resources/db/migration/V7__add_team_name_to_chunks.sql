-- ================================================================
-- V7__add_team_name_to_chunks.sql
-- Multi-tenant: team-based chunk isolation
-- ================================================================

ALTER TABLE document_chunks ADD COLUMN IF NOT EXISTS team_name VARCHAR(100);
CREATE INDEX IF NOT EXISTS idx_chunks_team ON document_chunks(team_name);

ALTER TABLE documents ADD COLUMN IF NOT EXISTS team_name VARCHAR(100);
