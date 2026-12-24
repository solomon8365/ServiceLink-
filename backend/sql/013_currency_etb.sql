-- ServiceLink: Ethiopian Birr (ETB) Primary Currency Support
-- Backward-compatible additive migration. Preserves any existing USD records without silent conversion.

ALTER TABLE services
    ADD COLUMN IF NOT EXISTS currency VARCHAR(10) NOT NULL DEFAULT 'ETB';

ALTER TABLE services
    DROP CONSTRAINT IF EXISTS chk_services_currency;

ALTER TABLE services
    ADD CONSTRAINT chk_services_currency CHECK (currency IN ('ETB', 'USD'));

ALTER TABLE service_packages
    ADD COLUMN IF NOT EXISTS currency VARCHAR(10) NOT NULL DEFAULT 'ETB';

ALTER TABLE service_packages
    DROP CONSTRAINT IF EXISTS chk_service_packages_currency;

ALTER TABLE service_packages
    ADD CONSTRAINT chk_service_packages_currency CHECK (currency IN ('ETB', 'USD'));

ALTER TABLE bookings
    ADD COLUMN IF NOT EXISTS currency VARCHAR(10) NOT NULL DEFAULT 'ETB';

ALTER TABLE bookings
    DROP CONSTRAINT IF EXISTS chk_bookings_currency;

ALTER TABLE bookings
    ADD CONSTRAINT chk_bookings_currency CHECK (currency IN ('ETB', 'USD'));
