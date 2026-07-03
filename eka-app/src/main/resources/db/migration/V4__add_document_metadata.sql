-- ================================================================
-- V4__add_document_metadata.sql
-- Added in Phase 2 for GitHub/Swagger connectors
-- ================================================================

ALTER TABLE documents ADD COLUMN IF NOT EXISTS repository VARCHAR(255);
ALTER TABLE documents ADD COLUMN IF NOT EXISTS api_name TEXT;
