-- ServiceLink: Provider Service Packages Quantity Support
-- Additive migration preserving all existing service_package_items rows (default quantity = 1).

ALTER TABLE service_package_items
    ADD COLUMN IF NOT EXISTS quantity SMALLINT NOT NULL DEFAULT 1;

ALTER TABLE service_package_items
    DROP CONSTRAINT IF EXISTS chk_service_package_items_quantity;

ALTER TABLE service_package_items
    ADD CONSTRAINT chk_service_package_items_quantity CHECK (quantity >= 1 AND quantity <= 20);
