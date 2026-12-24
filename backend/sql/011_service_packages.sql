-- ServiceLink: Smart Service Packages & Bundles (Stage 2)
-- Creates service_packages, service_package_items, and extends bookings/reviews for package bookings.

CREATE TABLE IF NOT EXISTS service_packages (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    provider_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL DEFAULT '',
    original_price NUMERIC(12,2) NOT NULL CHECK (original_price >= 0),
    discount_percent NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (discount_percent >= 0 AND discount_percent <= 90),
    package_price NUMERIC(12,2) NOT NULL CHECK (package_price >= 0),
    duration_minutes SMALLINT NOT NULL DEFAULT 120 CHECK (duration_minutes BETWEEN 30 AND 480),
    image_url TEXT,
    image_public_id VARCHAR(255),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    moderation_status VARCHAR(30) NOT NULL DEFAULT 'approved'
        CHECK (moderation_status IN ('approved', 'flagged', 'removed')),
    moderation_reason TEXT NOT NULL DEFAULT '',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_service_packages_provider ON service_packages(provider_id);
CREATE INDEX IF NOT EXISTS idx_service_packages_public ON service_packages(is_active, moderation_status);

CREATE TABLE IF NOT EXISTS service_package_items (
    package_id UUID NOT NULL REFERENCES service_packages(id) ON DELETE CASCADE,
    service_id UUID NOT NULL REFERENCES services(id) ON DELETE RESTRICT,
    sort_order SMALLINT NOT NULL DEFAULT 0,
    PRIMARY KEY (package_id, service_id)
);

ALTER TABLE bookings
    ALTER COLUMN service_id DROP NOT NULL,
    ADD COLUMN IF NOT EXISTS package_id UUID REFERENCES service_packages(id) ON DELETE RESTRICT;

ALTER TABLE bookings
    DROP CONSTRAINT IF EXISTS chk_bookings_service_or_package;

ALTER TABLE bookings
    ADD CONSTRAINT chk_bookings_service_or_package
        CHECK (num_nonnulls(service_id, package_id) = 1);

CREATE INDEX IF NOT EXISTS idx_bookings_package ON bookings(package_id) WHERE package_id IS NOT NULL;

ALTER TABLE reviews
    ALTER COLUMN service_id DROP NOT NULL,
    ADD COLUMN IF NOT EXISTS package_id UUID REFERENCES service_packages(id) ON DELETE CASCADE;
