package in.maturfpark.dto.response;

import lombok.Builder;

import java.time.OffsetDateTime;

@Builder
public record AdminUserResponse(Long id, String fullName, String mobileNumber, String email, boolean mobileVerified,
		boolean active, OffsetDateTime lastLoginAt, OffsetDateTime createdAt) {
}
