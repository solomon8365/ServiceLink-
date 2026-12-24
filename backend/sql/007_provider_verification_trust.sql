-- ServiceLink: Provider Verification & Trust System
-- Adds normalized provider_verification_documents table and submission tracking columns.

CREATE TABLE IF NOT EXISTS provider_verification_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    document_type VARCHAR(50) NOT NULL DEFAULT 'national_id',
    title VARCHAR(150) NOT NULL,
    file_url TEXT NOT NULL,
    public_id VARCHAR(255) NOT NULL DEFAULT '',
    resource_type VARCHAR(30) NOT NULL DEFAULT 'image',
    mime_type VARCHAR(80) NOT NULL DEFAULT '',
    status VARCHAR(30) NOT NULL DEFAULT 'submitted'
        CHECK (status IN ('submitted', 'approved', 'rejected')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_provider_verification_docs_provider
    ON provider_verification_documents(provider_id, created_at DESC);

ALTER TABLE provider_profiles
    ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS resubmission_count INTEGER NOT NULL DEFAULT 0;
