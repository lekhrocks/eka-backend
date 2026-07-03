-- ================================================================
-- V1__initial_schema.sql
-- Foundation tables for Engineering Knowledge Assistant
-- ================================================================

CREATE EXTENSION IF NOT EXISTS vector;

-- Users
CREATE TABLE users (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    email      VARCHAR(255) UNIQUE NOT NULL,
    name       VARCHAR(255),
    role       VARCHAR(50) NOT NULL DEFAULT 'DEVELOPER',
    provider   VARCHAR(50),
    created_at TIMESTAMPTZ DEFAULT now()
);

-- Ingestion Sources
CREATE TABLE sources (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name       VARCHAR(255) NOT NULL,
    type       VARCHAR(50)  NOT NULL,
    url        TEXT,
    config     JSONB,
    owner_id   UUID REFERENCES users(id),
    created_at TIMESTAMPTZ DEFAULT now()
);

-- Raw Documents
CREATE TABLE documents (
    id               UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id        UUID REFERENCES sources(id) ON DELETE CASCADE,
    title            TEXT,
    content          TEXT,
    file_path        TEXT,
    file_type        VARCHAR(50),
    language         VARCHAR(50),
    content_hash     VARCHAR(64) UNIQUE,
    ingestion_status VARCHAR(50) DEFAULT 'PENDING',
    ingested_at      TIMESTAMPTZ,
    created_at       TIMESTAMPTZ DEFAULT now()
);

-- Chunks + pgvector Embeddings
CREATE TABLE document_chunks (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    document_id UUID REFERENCES documents(id) ON DELETE CASCADE,
    content     TEXT    NOT NULL,
    embedding   vector(1536),
    chunk_index INT,
    repository  VARCHAR(255),
    branch      VARCHAR(100),
    file_path   TEXT,
    language    VARCHAR(50),
    section     TEXT,
    api_name    TEXT,
    service     TEXT,
    version     VARCHAR(50),
    owner       VARCHAR(255),
    tags        TEXT[],
    created_at  TIMESTAMPTZ DEFAULT now()
);

-- ANN index for vector similarity search
CREATE INDEX idx_chunks_embedding
    ON document_chunks USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);

-- Full-text index for keyword search
CREATE INDEX idx_chunks_fts
    ON document_chunks USING GIN (to_tsvector('english', content));

-- Conversations
CREATE TABLE conversations (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id    UUID REFERENCES users(id),
    title      TEXT,
    created_at TIMESTAMPTZ DEFAULT now(),
    updated_at TIMESTAMPTZ DEFAULT now()
);

-- Messages
CREATE TABLE messages (
    id              UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID REFERENCES conversations(id) ON DELETE CASCADE,
    role            VARCHAR(20) NOT NULL,
    content         TEXT        NOT NULL,
    citations       JSONB,
    tokens_used     INT,
    latency_ms      INT,
    created_at      TIMESTAMPTZ DEFAULT now()
);

-- Feedback
CREATE TABLE feedback (
    id         UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    message_id UUID REFERENCES messages(id),
    user_id    UUID REFERENCES users(id),
    rating     SMALLINT,
    comment    TEXT,
    created_at TIMESTAMPTZ DEFAULT now()
);
