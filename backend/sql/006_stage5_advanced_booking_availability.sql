-- ServiceLink: Advanced Booking & Availability Management System
-- Adds configurable slot_duration_minutes, reschedule audit columns, and DB-level active slot uniqueness.

ALTER TABLE provider_availability
    ADD COLUMN IF NOT EXISTS slot_duration_minutes SMALLINT NOT NULL DEFAULT 120
        CHECK (slot_duration_minutes IN (30, 60, 90, 120, 180));

ALTER TABLE bookings
    ADD COLUMN IF NOT EXISTS rescheduled_from_date DATE,
    ADD COLUMN IF NOT EXISTS rescheduled_from_time VARCHAR(40);

CREATE UNIQUE INDEX IF NOT EXISTS uq_bookings_active_provider_slot
    ON bookings (provider_id, booking_date, UPPER(TRIM(preferred_time)))
    WHERE status IN ('Pending', 'Accepted', 'In Progress');

CREATE UNIQUE INDEX IF NOT EXISTS uq_bookings_active_customer_slot
    ON bookings (customer_id, service_id, booking_date, UPPER(TRIM(preferred_time)))
    WHERE status IN ('Pending', 'Accepted', 'In Progress');
