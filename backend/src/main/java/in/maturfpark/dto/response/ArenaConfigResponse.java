package in.maturfpark.dto.response;

import lombok.Builder;

import java.util.List;

@Builder
public record ArenaConfigResponse(
        String arenaName,
        String whatsappNumber,
        String contactPhonePrimary,
        String contactPhoneSecondary,
        String contactEmail,
        String addressLine,
        int maxBookingHours,
        int bookingWindowDays,
        String timezone,
        String currency,
        List<TimeSlotResponse> slots
) {
}
