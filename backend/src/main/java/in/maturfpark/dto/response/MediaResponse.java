package in.maturfpark.dto.response;

import lombok.Builder;

/** Metadata returned after an upload; {@code url} is the servable media path. */
@Builder
public record MediaResponse(Long id, String url, String contentType, String fileName, long byteSize) {
}
