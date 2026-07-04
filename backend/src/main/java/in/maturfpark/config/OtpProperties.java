package in.maturfpark.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * OTP policy knobs (bound from {@code app.otp.*}). Defaults encode the product
 * rules: 6-digit code, valid 5 minutes, max 3 verify attempts, resend after 60s.
 */
@ConfigurationProperties(prefix = "app.otp")
public record OtpProperties(
        int length,
        long ttlSeconds,
        int maxAttempts,
        long resendCooldownSeconds
) {
    public OtpProperties {
        if (length <= 0) length = 6;
        if (ttlSeconds <= 0) ttlSeconds = 300;
        if (maxAttempts <= 0) maxAttempts = 3;
        if (resendCooldownSeconds <= 0) resendCooldownSeconds = 60;
    }
}
