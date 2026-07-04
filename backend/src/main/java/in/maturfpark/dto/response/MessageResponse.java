package in.maturfpark.dto.response;

import lombok.Builder;

/** Simple acknowledgement payload (e.g. password reset succeeded). */
@Builder
public record MessageResponse(
        String message
) {
}
