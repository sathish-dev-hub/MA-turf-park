-- Distinguish an admin-declined booking (REJECTED) from a customer/admin
-- cancellation (CANCELLED) so the customer's "My Bookings" view can show the
-- correct live status. Widen the status CHECK constraint accordingly.
ALTER TABLE bookings DROP CONSTRAINT ck_bookings_status;
ALTER TABLE bookings ADD CONSTRAINT ck_bookings_status
    CHECK (status IN ('PENDING', 'CONFIRMED', 'REJECTED', 'CANCELLED'));
