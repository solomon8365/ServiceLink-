-- Optional starter seed data for ServiceLink categories (safe / idempotent).
-- Accounts should be created through POST /api/auth/register (or an admin bootstrap script).

INSERT INTO categories (name, slug, description, icon_key, is_active)
VALUES
    ('Plumbing', 'plumbing', 'Pipe leaks, faucet installation, drain cleaning, and water heater service.', 'plumbing', TRUE),
    ('Electrical', 'electrical', 'Wiring inspection, breaker repair, lighting, and outlet upgrades.', 'electrical', TRUE),
    ('Cleaning', 'cleaning', 'Home deep cleaning, office sanitization, and move-out cleaning.', 'cleaning', TRUE),
    ('Painting', 'painting', 'Interior and exterior wall painting and surface preparation.', 'painting', TRUE),
    ('Carpentry', 'carpentry', 'Custom shelving, door repairs, cabinetry, and woodwork.', 'carpentry', TRUE),
    ('Computer Repair', 'computer-repair', 'Laptop diagnostics, OS recovery, and hardware upgrades.', 'computer_repair', TRUE)
ON CONFLICT (slug) DO NOTHING;
