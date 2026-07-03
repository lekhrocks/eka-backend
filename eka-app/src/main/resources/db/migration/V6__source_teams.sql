-- ================================================================
-- V6__source_teams.sql
-- Multi-tenant source visibility
-- ================================================================

CREATE TABLE source_teams (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    source_id UUID REFERENCES sources(id) ON DELETE CASCADE,
    team_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ DEFAULT now()
);

CREATE INDEX idx_source_teams_team ON source_teams(team_name);

ALTER TABLE users ADD COLUMN IF NOT EXISTS team_name VARCHAR(255);
