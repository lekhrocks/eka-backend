-- ================================================================
-- V2__prompt_templates.sql
-- Prompt template management
-- ================================================================

CREATE TABLE prompt_templates (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(255) UNIQUE NOT NULL,
    intent     VARCHAR(100),
    template   TEXT    NOT NULL,
    version    INT     DEFAULT 1,
    active     BOOLEAN DEFAULT true,
    created_at TIMESTAMPTZ DEFAULT now()
);

INSERT INTO prompt_templates (name, intent, template, version, active) VALUES
    ('default', 'GENERAL',
     'You are an engineering assistant. Answer the user question based on the provided context. '
     'If the context does not contain the answer, say so. Do not make up information.', 1, true),
    ('document_qa', 'DOCUMENT_QA',
     'You are a technical writer. Answer the question based strictly on the provided document excerpts. '
     'Cite the source file and section for each claim.', 1, true);
