package in.maturfpark.dto.response;

import lombok.Builder;

@Builder
public record SettingsResponse(String arenaName, String whatsappNumber, String contactPhonePrimary,
		String contactPhoneSecondary, String contactEmail, String addressLine, int openSlotIndex, int closeSlotIndex,
		int maxBookingHours, int bookingWindowDays, String timezone, String currency) {
}
