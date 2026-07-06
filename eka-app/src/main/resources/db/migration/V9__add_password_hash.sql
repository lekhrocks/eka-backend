-- ================================================================
-- V9__add_password_hash.sql
-- Support local email+password auth alongside OAuth2
-- ================================================================

ALTER TABLE users ADD COLUMN IF NOT EXISTS password_hash VARCHAR(255);
