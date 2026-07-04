package in.maturfpark.service;

import in.maturfpark.domain.entity.NotificationLog;
import in.maturfpark.domain.repository.NotificationLogRepository;
import in.maturfpark.dto.response.NotificationLogResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NotificationQueryService {

    private final NotificationLogRepository notificationLogRepository;

    @Transactional(readOnly = true)
    public Page<NotificationLogResponse> list(Pageable pageable) {
        return notificationLogRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::toResponse);
    }

    private NotificationLogResponse toResponse(NotificationLog log) {
        return NotificationLogResponse.builder()
                .id(log.getId())
                .bookingId(log.getBookingId())
                .channel(log.getChannel().name())
                .recipient(log.getRecipient())
                .messageBody(log.getMessageBody())
                .deliveryType(log.getDeliveryType().name())
                .status(log.getStatus().name())
                .createdAt(log.getCreatedAt())
                .build();
    }
}
