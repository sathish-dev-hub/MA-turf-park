package in.maturfpark.dto.mapper;

import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.BookingStatusHistory;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.dto.response.AdminBookingResponse;
import in.maturfpark.dto.response.BookingResponse;
import in.maturfpark.dto.response.BookingStatusHistoryResponse;
import in.maturfpark.util.SlotTimeUtil;

import java.util.List;

public final class BookingMapper {

	private BookingMapper() {
	}

	public static BookingResponse toPublicResponse(Booking booking, Turf turf, String whatsappUrl) {
		return toPublicResponse(booking, turf, whatsappUrl, null);
	}

	public static BookingResponse toPublicResponse(Booking booking, Turf turf, String whatsappUrl, String adminComment) {
		return BookingResponse.builder().id(booking.getBookingCode()).name(booking.getCustomerName())
				.mobile(booking.getCustomerMobile()).turfId(turf != null ? turf.getSlug() : null)
				.date(booking.getBookingDate())
				.time(SlotTimeUtil.startLabel(booking.getStartSlotIndex())).hours(booking.getDurationHours())
				.status(capitalize(booking.getStatus().name()))
				.paymentStatus(capitalize(booking.getPaymentStatus().name())).hourlyRate(booking.getHourlyRate())
				.totalAmount(booking.getTotalAmount()).notes(booking.getNotes()).adminComment(adminComment)
				.createdAt(booking.getCreatedAt()).whatsappUrl(whatsappUrl).build();
	}

	public static AdminBookingResponse toAdminResponse(Booking booking, Turf turf, List<BookingStatusHistory> history) {
		return toAdminResponse(booking, turf, history, latestRejectReason(booking, history));
	}

	public static AdminBookingResponse toAdminResponse(Booking booking, Turf turf, List<BookingStatusHistory> history,
			String rejectReason) {
		List<BookingStatusHistoryResponse> historyResponses = history.stream().map(BookingMapper::toHistoryResponse)
				.toList();
		return AdminBookingResponse.builder().id(booking.getId()).bookingCode(booking.getBookingCode())
				.turfId(turf != null ? turf.getSlug() : null).turfName(turf != null ? turf.getName() : null)
				.customerName(booking.getCustomerName()).customerMobile(booking.getCustomerMobile())
				.date(booking.getBookingDate()).time(SlotTimeUtil.startLabel(booking.getStartSlotIndex()))
				.hours(booking.getDurationHours()).status(booking.getStatus().name())
				.paymentStatus(booking.getPaymentStatus().name()).hourlyRate(booking.getHourlyRate())
				.totalAmount(booking.getTotalAmount()).source(booking.getSource().name()).notes(booking.getNotes())
				.rejectReason(rejectReason).createdAt(booking.getCreatedAt()).history(historyResponses).build();
	}

	/** Latest rejection note for a rejected booking, else {@code null}. */
	private static String latestRejectReason(Booking booking, List<BookingStatusHistory> history) {
		if (booking.getStatus() != BookingStatus.REJECTED || history == null) {
			return null;
		}
		String reason = null;
		for (BookingStatusHistory h : history) {
			if (h.getToStatus() == BookingStatus.REJECTED) {
				// history is ordered ascending, so the last match is the most recent.
				reason = h.getReason();
			}
		}
		return reason;
	}

	private static BookingStatusHistoryResponse toHistoryResponse(BookingStatusHistory h) {
		return BookingStatusHistoryResponse.builder()
				.fromStatus(h.getFromStatus() != null ? h.getFromStatus().name() : null)
				.toStatus(h.getToStatus().name()).changedBy(h.getChangedBy()).changedAt(h.getChangedAt())
				.reason(h.getReason()).build();
	}

	private static String capitalize(String value) {
		if (value == null || value.isEmpty())
			return value;
		return value.charAt(0) + value.substring(1).toLowerCase();
	}
}
