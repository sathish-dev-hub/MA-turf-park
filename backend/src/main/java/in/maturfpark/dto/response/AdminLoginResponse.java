package in.maturfpark.dto.response;

import lombok.Builder;

@Builder
public record AdminLoginResponse(
        String accessToken,
        long expiresIn,
        AdminUserSummary user
) {

    @Builder
    public record AdminUserSummary(
            Long id,
            String username,
            String fullName,
            String role
    ) {
    }
}
