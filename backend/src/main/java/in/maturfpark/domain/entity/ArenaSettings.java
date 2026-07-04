package in.maturfpark.domain.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "arena_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ArenaSettings {

    @Id
    private Short id;

    @Column(name = "arena_name", nullable = false, length = 120)
    private String arenaName;

    @Column(name = "whatsapp_number", nullable = false, length = 15)
    private String whatsappNumber;

    @Column(name = "contact_phone_primary", length = 15)
    private String contactPhonePrimary;

    @Column(name = "contact_phone_secondary", length = 15)
    private String contactPhoneSecondary;

    @Column(name = "contact_email", length = 120)
    private String contactEmail;

    @Column(name = "address_line", columnDefinition = "text")
    private String addressLine;

    @Column(name = "open_slot_index", nullable = false)
    private Short openSlotIndex;

    @Column(name = "close_slot_index", nullable = false)
    private Short closeSlotIndex;

    @Column(name = "max_booking_hours", nullable = false)
    private Short maxBookingHours;

    @Column(name = "booking_window_days", nullable = false)
    private Short bookingWindowDays;

    @Column(nullable = false, length = 40)
    private String timezone;

    @Column(nullable = false, length = 3)
    private String currency;
}
