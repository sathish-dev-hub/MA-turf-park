package in.maturfpark.dto.response;

import in.maturfpark.domain.enums.OtpPurpose;
import lombok.Builder;

/**
 * Returned when an OTP has been dispatched (register / resend / forgot-password).
 * Drives the client's "enter OTP" screen and the resend countdown.
 */
@Builder
public record OtpChallengeResponse(
        String message,
        OtpPurpose purpose,
        long expiresInSeconds,
        long resendAvailableInSeconds
) {
}
