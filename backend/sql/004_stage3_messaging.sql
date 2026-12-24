-- ServiceLink Stage 3: Real-Time Customer and Provider Messaging System
-- Safe for repeated runs via IF NOT EXISTS.

CREATE EXTENSION IF NOT EXISTS "pgcrypto";

-- 1. Conversations
CREATE TABLE IF NOT EXISTS conversations (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    booking_id UUID REFERENCES bookings(id) ON DELETE SET NULL,
    last_message_preview VARCHAR(200) NOT NULL DEFAULT '',
    last_message_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (customer_id <> provider_id)
);

-- Prevent duplicate conversations for the same booking or same customer-provider general thread
CREATE UNIQUE INDEX IF NOT EXISTS idx_conversations_booking_unique
    ON conversations(booking_id) WHERE booking_id IS NOT NULL;
CREATE UNIQUE INDEX IF NOT EXISTS idx_conversations_pair_general_unique
    ON conversations(customer_id, provider_id) WHERE booking_id IS NULL;

CREATE INDEX IF NOT EXISTS idx_conversations_customer_last
    ON conversations(customer_id, last_message_at DESC NULLS LAST, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_conversations_provider_last
    ON conversations(provider_id, last_message_at DESC NULLS LAST, updated_at DESC);

-- 2. Messages
CREATE TABLE IF NOT EXISTS messages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    conversation_id UUID NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    sender_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    message_text TEXT NOT NULL CHECK (char_length(message_text) BETWEEN 1 AND 2000),
    message_type VARCHAR(30) NOT NULL DEFAULT 'text'
        CHECK (message_type IN ('text', 'system')),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_messages_conversation_created
    ON messages(conversation_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_messages_unread_recipient
    ON messages(conversation_id, is_read, sender_id) WHERE is_read = FALSE;
