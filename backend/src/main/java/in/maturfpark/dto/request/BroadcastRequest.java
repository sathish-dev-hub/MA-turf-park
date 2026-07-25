package in.maturfpark.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Admin broadcast message sent to all active, mobile-verified customers. */
public record BroadcastRequest(

		@NotBlank(message = "message is required") @Size(max = 1000, message = "message must be at most 1000 characters") String message) {
}
