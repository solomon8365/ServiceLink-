-- ServiceLink: Username-Based Authentication Migration
-- Adds unique, normalized lowercase username column to users while preserving emails and existing accounts.

ALTER TABLE users
    ADD COLUMN IF NOT EXISTS username VARCHAR(50);

WITH normalized_candidates AS (
    SELECT
        id,
        created_at,
        CASE
            WHEN LENGTH(cleaned) < 3 THEN 'user_' || SUBSTRING(REPLACE(id::text, '-', ''), 1, 6)
            ELSE LEFT(cleaned, 24)
        END AS base_username
    FROM (
        SELECT
            id,
            created_at,
            REGEXP_REPLACE(
                REGEXP_REPLACE(
                    REGEXP_REPLACE(
                        LOWER(SPLIT_PART(email, '@', 1)),
                        '[^a-z0-9._-]',
                        '_',
                        'g'
                    ),
                    '\.{2,}',
                    '.',
                    'g'
                ),
                '^[._-]+|[._-]+$',
                '',
                'g'
            ) AS cleaned
        FROM users
        WHERE username IS NULL OR BTRIM(username) = ''
    ) s
),
ranked_candidates AS (
    SELECT
        id,
        base_username,
        ROW_NUMBER() OVER (PARTITION BY base_username ORDER BY created_at ASC, id ASC) AS seq
    FROM normalized_candidates
),
assigned_usernames AS (
    SELECT
        id,
        CASE
            WHEN seq = 1 AND NOT EXISTS (
                SELECT 1 FROM users u2 WHERE LOWER(u2.username) = LOWER(ranked_candidates.base_username)
            ) THEN base_username
            ELSE LEFT(base_username, 24) || '_' || seq::text
        END AS final_username
    FROM ranked_candidates
)
UPDATE users u
SET username = a.final_username,
    updated_at = NOW()
FROM assigned_usernames a
WHERE u.id = a.id
  AND (u.username IS NULL OR BTRIM(u.username) = '');

ALTER TABLE users
    ALTER COLUMN username SET NOT NULL;

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username_lower
    ON users (LOWER(username));

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'chk_users_username_format'
    ) THEN
        ALTER TABLE users
            ADD CONSTRAINT chk_users_username_format
            CHECK (username ~ '^[a-z0-9][a-z0-9._-]{1,28}[a-z0-9]$' AND username !~ '\.\.');
    END IF;
END $$;
