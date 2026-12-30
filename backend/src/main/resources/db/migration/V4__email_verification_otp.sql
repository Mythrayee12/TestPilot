-- Add hashed 6-digit OTP code support for inline email verification during login.
ALTER TABLE email_verification_tokens
    ADD COLUMN otp_hash VARCHAR(64);

CREATE INDEX idx_email_verification_tokens_otp_hash
    ON email_verification_tokens (otp_hash)
    WHERE otp_hash IS NOT NULL;
