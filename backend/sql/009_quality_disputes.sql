-- ServiceLink: Service Quality & Dispute Resolution System (Stage 2)
-- Adds completion evidence, customer confirmation, categorized disputes, evidence table, and immutable history.

ALTER TABLE bookings
    ADD COLUMN IF NOT EXISTS completion_note TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS completion_submitted_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS customer_confirmed_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS quality_status VARCHAR(30) NOT NULL DEFAULT 'none'
        CHECK (quality_status IN ('none', 'awaiting_confirmation', 'confirmed', 'disputed'));

CREATE TABLE IF NOT EXISTS booking_completion_evidence (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    booking_id UUID NOT NULL REFERENCES bookings(id) ON DELETE CASCADE,
    provider_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    file_url TEXT NOT NULL,
    public_id VARCHAR(255) NOT NULL DEFAULT '',
    mime_type VARCHAR(80) NOT NULL DEFAULT '',
    caption VARCHAR(200) NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_booking_completion_evidence_booking
    ON booking_completion_evidence(booking_id, created_at DESC);

ALTER TABLE complaints
    ADD COLUMN IF NOT EXISTS category VARCHAR(50) NOT NULL DEFAULT 'other'
        CHECK (category IN ('incomplete_work', 'poor_quality', 'no_show', 'overcharge', 'damage', 'behavior', 'other'));

CREATE UNIQUE INDEX IF NOT EXISTS uq_complaints_active_booking
    ON complaints (booking_id)
    WHERE booking_id IS NOT NULL AND status IN ('Open', 'Under Review');

CREATE TABLE IF NOT EXISTS complaint_evidence (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    complaint_id UUID NOT NULL REFERENCES complaints(id) ON DELETE CASCADE,
    uploaded_by UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    uploader_role VARCHAR(20) NOT NULL CHECK (uploader_role IN ('customer', 'provider')),
    file_url TEXT NOT NULL,
    public_id VARCHAR(255) NOT NULL DEFAULT '',
    mime_type VARCHAR(80) NOT NULL DEFAULT '',
    caption VARCHAR(200) NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_complaint_evidence_complaint
    ON complaint_evidence(complaint_id, created_at DESC);

CREATE TABLE IF NOT EXISTS complaint_history (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    complaint_id UUID NOT NULL REFERENCES complaints(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL,
    note TEXT NOT NULL DEFAULT '',
    changed_by UUID REFERENCES users(id) ON DELETE SET NULL,
    actor_role VARCHAR(20) NOT NULL DEFAULT 'system',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_complaint_history_complaint
    ON complaint_history(complaint_id, created_at ASC);
