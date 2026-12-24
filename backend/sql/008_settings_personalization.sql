-- ServiceLink: Advanced Settings & Personalization System
-- Adds user_preferences and account_deletion_requests tables.

CREATE TABLE IF NOT EXISTS user_preferences (
    user_id UUID PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    notification_prefs JSONB NOT NULL DEFAULT '{"booking_updates":true,"provider_responses":true,"messages":true,"reminders":true,"promotions":false}'::jsonb,
    theme_mode VARCHAR(20) NOT NULL DEFAULT 'system'
        CHECK (theme_mode IN ('light', 'dark', 'system')),
    language VARCHAR(10) NOT NULL DEFAULT 'en'
        CHECK (language IN ('en', 'am')),
    date_format VARCHAR(30) NOT NULL DEFAULT 'yyyy-MM-dd',
    currency_display VARCHAR(10) NOT NULL DEFAULT 'ETB'
        CHECK (currency_display IN ('ETB', 'USD')),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS account_deletion_requests (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reason TEXT NOT NULL DEFAULT '',
    status VARCHAR(30) NOT NULL DEFAULT 'pending'
        CHECK (status IN ('pending', 'reviewed', 'completed', 'cancelled')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_account_deletion_requests_user
    ON account_deletion_requests(user_id, created_at DESC);
