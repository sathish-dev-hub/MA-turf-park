-- `reason` now holds a fixed category (Maintenance, Rain, Owner Booking, ...);
-- `custom_reason` carries the free-text detail when the category is "Other".
ALTER TABLE slot_blocks ADD COLUMN custom_reason VARCHAR(200);
