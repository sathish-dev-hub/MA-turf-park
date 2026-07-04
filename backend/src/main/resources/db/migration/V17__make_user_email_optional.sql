-- Registration now identifies a customer by mobile number + WhatsApp OTP only;
-- email is no longer collected at sign-up. Existing rows keep their email, but
-- new accounts may have none, so the column becomes nullable. The unique
-- constraint is retained (PostgreSQL treats multiple NULLs as distinct).
ALTER TABLE users ALTER COLUMN email DROP NOT NULL;
