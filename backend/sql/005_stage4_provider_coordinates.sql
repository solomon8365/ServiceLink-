-- ServiceLink Stage 4: GPS Location and Google Maps Integration
-- Adds optional latitude/longitude coordinates to provider_profiles while preserving text location.

ALTER TABLE provider_profiles
    ADD COLUMN IF NOT EXISTS latitude DOUBLE PRECISION
        CHECK (latitude IS NULL OR (latitude BETWEEN -90 AND 90)),
    ADD COLUMN IF NOT EXISTS longitude DOUBLE PRECISION
        CHECK (longitude IS NULL OR (longitude BETWEEN -180 AND 180));

CREATE INDEX IF NOT EXISTS idx_provider_profiles_coords
    ON provider_profiles(latitude, longitude)
    WHERE latitude IS NOT NULL AND longitude IS NOT NULL;
