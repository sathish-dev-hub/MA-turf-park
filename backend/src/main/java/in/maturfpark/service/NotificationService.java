package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.NotificationLog;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.NotificationChannel;
import in.maturfpark.domain.enums.NotificationDeliveryType;
import in.maturfpark.domain.enums.NotificationStatus;
import in.maturfpark.domain.repository.NotificationLogRepository;
import in.maturfpark.util.SlotTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationLogRepository notificationLogRepository;
    private final ArenaSettingsService arenaSettingsService;

    /**
     * Builds the WhatsApp deep-link for a booking and records it in the notification log.
     * Phase 1 uses a wa.me deep-link (client opens it); Phase 2 can swap in the Business API.
     */
    @Transactional
    public String logBookingNotification(Booking booking, Turf turf) {
        ArenaSettings settings = arenaSettingsService.get();
        String message = buildMessage(booking, turf);
        String url = "https://wa.me/" + settings.getWhatsappNumber()
                + "?text=" + URLEncoder.encode(message, StandardCharsets.UTF_8);

        NotificationLog log = NotificationLog.builder()
                .bookingId(booking.getId())
                .channel(NotificationChannel.WHATSAPP)
                .recipient(settings.getWhatsappNumber())
                .messageBody(message)
                .deliveryType(NotificationDeliveryType.DEEP_LINK)
                .status(NotificationStatus.SENT)
                .build();
        notificationLogRepository.save(log);

        return url;
    }

    private String buildMessage(Booking booking, Turf turf) {
        int hours = booking.getDurationHours();
        String range = SlotTimeUtil.rangeLabel(booking.getStartSlotIndex(), hours);
        return "Hello, I want to book " + turf.getName()
                + " on " + booking.getBookingDate()
                + " from " + range
                + " (" + hours + " hour" + (hours > 1 ? "s" : "") + ")"
                + ". Name: " + booking.getCustomerName()
                + ", Mobile: " + booking.getCustomerMobile()
                + ". Amount: \u20B9" + booking.getTotalAmount().toPlainString()
                + ". Booking ID: " + booking.getBookingCode() + ".";
    }
}
