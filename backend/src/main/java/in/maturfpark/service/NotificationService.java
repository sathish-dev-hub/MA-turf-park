package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.Event;
import in.maturfpark.domain.entity.NotificationLog;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.entity.User;
import in.maturfpark.domain.enums.NotificationChannel;
import in.maturfpark.domain.enums.NotificationDeliveryType;
import in.maturfpark.domain.enums.NotificationStatus;
import in.maturfpark.domain.repository.NotificationLogRepository;
import in.maturfpark.domain.repository.UserRepository;
import in.maturfpark.util.SlotTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class NotificationService {

	private static final DateTimeFormatter EVENT_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");

	private final NotificationLogRepository notificationLogRepository;
	private final ArenaSettingsService arenaSettingsService;
	private final UserRepository userRepository;
	private final WhatsAppClient whatsAppClient;

	/**
	 * Sends a WhatsApp announcement to every active, mobile-verified customer and
	 * logs each send. Returns the number of recipients.
	 */
	@Transactional
	public int broadcast(String message) {
		List<User> recipients = userRepository.findByActiveTrueAndMobileVerifiedTrue();
		for (User user : recipients) {
			whatsAppClient.sendAnnouncement(user.getMobileNumber(), message);
			NotificationLog log = NotificationLog.builder().channel(NotificationChannel.WHATSAPP)
					.recipient(user.getMobileNumber()).messageBody(message)
					.deliveryType(NotificationDeliveryType.API).status(NotificationStatus.SENT).build();
			notificationLogRepository.save(log);
		}
		return recipients.size();
	}

	/** Builds and broadcasts the "registration open" message for a published event. */
	@Transactional
	public int broadcastEventPublished(Event event) {
		StringBuilder message = new StringBuilder();
		message.append("\uD83C\uDFC6 ").append(event.getTitle()).append("\nRegistration Open.\nDate: ")
				.append(event.getEventDate().format(EVENT_DATE));
		if (event.getRegistrationLink() != null && !event.getRegistrationLink().isBlank()) {
			message.append("\nRegister: ").append(event.getRegistrationLink());
		}
		return broadcast(message.toString());
	}

	/**
	 * Builds the WhatsApp deep-link for a booking and records it in the
	 * notification log. Phase 1 uses a wa.me deep-link (client opens it); Phase 2
	 * can swap in the Business API.
	 */
	@Transactional
	public String logBookingNotification(Booking booking, Turf turf) {
		ArenaSettings settings = arenaSettingsService.get();
		String message = buildMessage(booking, turf);
		String url = "https://wa.me/" + settings.getWhatsappNumber() + "?text="
				+ URLEncoder.encode(message, StandardCharsets.UTF_8);

		NotificationLog log = NotificationLog.builder().bookingId(booking.getId()).channel(NotificationChannel.WHATSAPP)
				.recipient(settings.getWhatsappNumber()).messageBody(message)
				.deliveryType(NotificationDeliveryType.DEEP_LINK).status(NotificationStatus.SENT).build();
		notificationLogRepository.save(log);

		return url;
	}

	private String buildMessage(Booking booking, Turf turf) {
		int hours = booking.getDurationHours();
		String range = SlotTimeUtil.rangeLabel(booking.getStartSlotIndex(), hours);
		return "Hello, I want to book " + turf.getName() + " on " + booking.getBookingDate() + " from " + range + " ("
				+ hours + " hour" + (hours > 1 ? "s" : "") + ")" + ". Name: " + booking.getCustomerName() + ", Mobile: "
				+ booking.getCustomerMobile() + ". Amount: \u20B9" + booking.getTotalAmount().toPlainString()
				+ ". Booking ID: " + booking.getBookingCode() + ".";
	}
}
