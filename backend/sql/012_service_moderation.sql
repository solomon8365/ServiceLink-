-- ServiceLink: Smart Service Moderation & Automatic Suspension (Migration 012)

ALTER TABLE services
    ADD COLUMN IF NOT EXISTS moderation_status VARCHAR(30) NOT NULL DEFAULT 'approved'
        CHECK (moderation_status IN ('approved', 'flagged', 'temporarily_suspended', 'permanently_deactivated')),
    ADD COLUMN IF NOT EXISTS moderation_reason TEXT NOT NULL DEFAULT '',
    ADD COLUMN IF NOT EXISTS moderated_at TIMESTAMPTZ,
    ADD COLUMN IF NOT EXISTS moderated_by UUID REFERENCES users(id) ON DELETE SET NULL;

CREATE INDEX IF NOT EXISTS idx_services_moderation_status
    ON services(moderation_status, is_active);

CREATE TABLE IF NOT EXISTS moderation_settings (
    key VARCHAR(80) PRIMARY KEY,
    int_value INTEGER NOT NULL CHECK (int_value >= 1),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

INSERT INTO moderation_settings (key, int_value)
VALUES
    ('flag_threshold', 3),
    ('auto_suspend_threshold', 5)
ON CONFLICT (key) DO NOTHING;

CREATE TABLE IF NOT EXISTS service_reports (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id UUID NOT NULL REFERENCES services(id) ON DELETE CASCADE,
    customer_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason VARCHAR(50) NOT NULL
        CHECK (reason IN (
            'misleading_info',
            'fake_or_suspicious',
            'inappropriate_content',
            'incorrect_pricing',
            'duplicate_listing',
            'provider_misconduct',
            'other'
        )),
    details TEXT NOT NULL DEFAULT '',
    evidence_url TEXT,
    evidence_public_id VARCHAR(255) NOT NULL DEFAULT '',
    status VARCHAR(20) NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'validated', 'rejected')),
    reviewed_by UUID REFERENCES users(id) ON DELETE SET NULL,
    review_note TEXT NOT NULL DEFAULT '',
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_service_reports_customer_service UNIQUE (service_id, customer_id)
);

CREATE INDEX IF NOT EXISTS idx_service_reports_service_status
    ON service_reports(service_id, status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_service_reports_customer
    ON service_reports(customer_id, created_at DESC);

CREATE TABLE IF NOT EXISTS service_moderation_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id UUID NOT NULL REFERENCES services(id) ON DELETE CASCADE,
    action VARCHAR(40) NOT NULL
        CHECK (action IN (
            'flagged',
            'temporarily_suspended',
            'restored',
            'permanently_deactivated',
            'report_validated',
            'report_rejected',
            'appeal_submitted',
            'appeal_approved',
            'appeal_rejected'
        )),
    actor_type VARCHAR(20) NOT NULL DEFAULT 'system'
        CHECK (actor_type IN ('system', 'admin', 'provider')),
    actor_id UUID REFERENCES users(id) ON DELETE SET NULL,
    reason TEXT NOT NULL DEFAULT '',
    report_count_snapshot INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_service_moderation_events_service
    ON service_moderation_events(service_id, created_at DESC);

CREATE TABLE IF NOT EXISTS service_moderation_appeals (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id UUID NOT NULL REFERENCES services(id) ON DELETE CASCADE,
    provider_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    message TEXT NOT NULL,
    evidence_url TEXT,
    evidence_public_id VARCHAR(255) NOT NULL DEFAULT '',
    status VARCHAR(20) NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'approved', 'rejected')),
    admin_note TEXT NOT NULL DEFAULT '',
    reviewed_by UUID REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_service_moderation_appeals_pending
    ON service_moderation_appeals(service_id)
    WHERE status = 'pending';

CREATE INDEX IF NOT EXISTS idx_service_moderation_appeals_provider
    ON service_moderation_appeals(provider_id, created_at DESC);
