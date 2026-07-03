-- ================================================================
-- V3__failed_jobs.sql
-- Dead letter queue persistence for manual retry
-- ================================================================

CREATE TABLE failed_jobs (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id    UUID REFERENCES sources(id),
    event_json   JSONB,
    error        TEXT,
    retry_count  INT DEFAULT 0,
    created_at   TIMESTAMPTZ DEFAULT now()
);
