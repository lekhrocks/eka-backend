-- ================================================================
-- V5__reranker_signals.sql
-- Feedback signals for Cohere reranker fine-tuning
-- ================================================================

CREATE TABLE reranker_signals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    query TEXT NOT NULL,
    chunk_ids UUID[] NOT NULL,
    clicked_chunk_id UUID,
    rating SMALLINT,
    implicit BOOLEAN DEFAULT false,
    created_at TIMESTAMPTZ DEFAULT now()
);
