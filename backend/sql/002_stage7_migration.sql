-- Stage 7 Incremental Non-Destructive Migration for existing ServiceLink PostgreSQL databases.

ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_url TEXT;
ALTER TABLE users ADD COLUMN IF NOT EXISTS avatar_public_id VARCHAR(255);

ALTER TABLE provider_profiles ADD COLUMN IF NOT EXISTS avatar_public_id VARCHAR(255);
ALTER TABLE services ADD COLUMN IF NOT EXISTS image_public_id VARCHAR(255);
ALTER TABLE categories ADD COLUMN IF NOT EXISTS image_public_id VARCHAR(255);

ALTER TABLE notifications ADD COLUMN IF NOT EXISTS type VARCHAR(60) NOT NULL DEFAULT 'general';
ALTER TABLE notifications ADD COLUMN IF NOT EXISTS data JSONB NOT NULL DEFAULT '{}'::jsonb;

CREATE TABLE IF NOT EXISTS device_fcm_tokens (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    fcm_token TEXT NOT NULL UNIQUE,
    platform VARCHAR(30) NOT NULL DEFAULT 'android',
    device_name VARCHAR(120) NOT NULL DEFAULT '',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_unread ON notifications(user_id, is_read) WHERE is_read = FALSE;
CREATE INDEX IF NOT EXISTS idx_device_fcm_tokens_user_active ON device_fcm_tokens(user_id, is_active);
