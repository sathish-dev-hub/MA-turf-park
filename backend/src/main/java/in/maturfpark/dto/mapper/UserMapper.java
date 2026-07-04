package in.maturfpark.dto.mapper;

import in.maturfpark.domain.entity.User;
import in.maturfpark.dto.response.AuthResponse;

/** Maps {@link User} entities to their outward-facing summary. */
public final class UserMapper {

    private UserMapper() {
    }

    public static AuthResponse.UserSummary toSummary(User user) {
        return AuthResponse.UserSummary.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .mobileNumber(user.getMobileNumber())
                .mobileVerified(Boolean.TRUE.equals(user.getMobileVerified()))
                .memberSince(user.getCreatedAt())
                .build();
    }
}
