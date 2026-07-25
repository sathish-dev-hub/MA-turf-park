-- Allow OTPs issued for changing a verified customer's mobile number.
ALTER TABLE otp_verifications DROP CONSTRAINT ck_otp_purpose;
ALTER TABLE otp_verifications
    ADD CONSTRAINT ck_otp_purpose CHECK (purpose IN ('REGISTRATION', 'PASSWORD_RESET', 'MOBILE_CHANGE'));
