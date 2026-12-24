-- ServiceLink: Provider Performance Analytics & Business Insights (Stage 2)
-- Adds composite indexes to keep provider analytics aggregations fast.

CREATE INDEX IF NOT EXISTS idx_bookings_provider_created
    ON bookings(provider_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_booking_history_booking_status_created
    ON booking_status_history(booking_id, status, created_at ASC);

CREATE INDEX IF NOT EXISTS idx_reviews_provider_created
    ON reviews(provider_id, created_at DESC);
