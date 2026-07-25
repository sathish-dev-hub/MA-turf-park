-- bookings.customer_id predates the users table (bookings: V6, users: V15), so
-- it was never given a foreign key. Guest bookings (customer_id IS NULL) are a
-- valid, pre-existing state; this only targets NON-NULL values that don't
-- correspond to any current user (e.g. early WEB/ADMIN test bookings), which
-- would otherwise fail the ALTER TABLE below.
UPDATE bookings b
SET customer_id = NULL
WHERE b.customer_id IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM users u WHERE u.id = b.customer_id);

ALTER TABLE bookings
    ADD CONSTRAINT fk_bookings_customer FOREIGN KEY (customer_id) REFERENCES users (id);
