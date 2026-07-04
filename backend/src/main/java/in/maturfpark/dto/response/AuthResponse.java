package in.maturfpark.dto.response;

import lombok.Builder;

import java.time.OffsetDateTime;

/** Returned after a successful customer login or OTP-verified registration (auto-login). */
@Builder
public record AuthResponse(
        String accessToken,
        long expiresIn,
        UserSummary user
) {

    @Builder
    public record UserSummary(
            Long id,
            String fullName,
            String email,
            String mobileNumber,
            boolean mobileVerified,
            OffsetDateTime memberSince
    ) {
    }
}
