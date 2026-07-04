package in.maturfpark.dto.response;

import lombok.Builder;

import java.time.OffsetDateTime;

@Builder
public record ContactInquiryResponse(
        Long id,
        String name,
        String mobile,
        String email,
        String message,
        String status,
        OffsetDateTime createdAt
) {
}
