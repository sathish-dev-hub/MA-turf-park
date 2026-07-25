package in.maturfpark.dto.response;

import lombok.Builder;

import java.time.LocalDate;
import java.time.OffsetDateTime;

@Builder
public record UserProfileResponse(Long id, String fullName, String mobileNumber, boolean mobileVerified,
		Long profileImageId, String profileImageUrl, OffsetDateTime memberSince, long totalBookings,
		LocalDate lastBookingDate, long upcomingBookings) {
}
