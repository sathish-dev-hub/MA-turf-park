package in.maturfpark.dto.request;

import jakarta.validation.constraints.*;

/** Editable arena settings (admin). Slot window / timezone / currency are fixed. */
public record SettingsRequest(

		@NotBlank(message = "arenaName is required") @Size(max = 120) String arenaName,

		@NotBlank(message = "whatsappNumber is required") @Size(max = 15) String whatsappNumber,

		@Size(max = 15) String contactPhonePrimary,

		@Size(max = 15) String contactPhoneSecondary,

		@Size(max = 120) String contactEmail,

		@Size(max = 500) String addressLine,

		@NotNull @Min(1) @Max(8) Integer maxBookingHours,

		@NotNull @Min(1) @Max(60) Integer bookingWindowDays) {
}
