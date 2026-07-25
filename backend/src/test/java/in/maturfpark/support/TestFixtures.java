package in.maturfpark.support;

import in.maturfpark.domain.entity.AdminUser;
import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.OtpVerification;
import in.maturfpark.domain.entity.SlotReservation;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.entity.User;
import in.maturfpark.domain.enums.AdminRole;
import in.maturfpark.domain.enums.BookingSource;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.domain.enums.PaymentStatus;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.enums.ReservationStatus;
import in.maturfpark.dto.request.AdminLoginRequest;
import in.maturfpark.dto.request.CreateBookingRequest;
import in.maturfpark.dto.request.RegisterRequest;
import in.maturfpark.dto.request.UserLoginRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Central factory for test data. Every method returns a Lombok builder pre-filled
 * with valid defaults, so a test states only the fields it actually cares about:
 *
 * <pre>{@code
 * Turf t = TestFixtures.turf().slug("football-5s").build();
 * Booking b = TestFixtures.booking().status(BookingStatus.CONFIRMED).build();
 * }</pre>
 *
 * Keeps setup out of the tests themselves (no duplicated entity construction).
 */
public final class TestFixtures {

    public static final String VALID_MOBILE = "9876543210";
    public static final String VALID_PASSWORD = "Password@123";
    public static final BigDecimal WEEKDAY_RATE = new BigDecimal("800.00");

    private TestFixtures() {
    }

    // --- Entities -----------------------------------------------------------

    public static Turf.TurfBuilder turf() {
        return Turf.builder()
                .id(1L)
                .slug("football-5s")
                .name("Football 5s Arena")
                .sport("Football")
                .tagline("5-a-side high-energy pitch")
                .description("Flagship pitch")
                .highlights(List.of("Shock-pad turf", "LED lights"))
                .capacity("10 players")
                .size("30m x 20m")
                .surface("FIFA-grade turf")
                .rating(new BigDecimal("4.8"))
                .reviewCount(214)
                .accentClass("from-emerald-500/30")
                .heroImageUrl("/images/football-night.png")
                .sortOrder(0)
                .active(true)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now());
    }

    public static Booking.BookingBuilder booking() {
        return Booking.builder()
                .id(100L)
                .bookingCode("BK-123456")
                .turfId(1L)
                .customerName("Test Player")
                .customerMobile(VALID_MOBILE)
                .bookingDate(LocalDate.now().plusDays(1))
                .startSlotIndex((short) 5)
                .durationHours((short) 1)
                .hourlyRate(WEEKDAY_RATE)
                .totalAmount(WEEKDAY_RATE)
                .status(BookingStatus.PENDING)
                .paymentStatus(PaymentStatus.UNPAID)
                .source(BookingSource.WEB)
                .version(0);
    }

    public static AdminUser.AdminUserBuilder admin() {
        return AdminUser.builder()
                .id(1L)
                .username(VALID_MOBILE)
                .passwordHash("$2a$10$hashedvalue")
                .fullName("MA Turf Park Admin")
                .role(AdminRole.SUPER_ADMIN)
                .active(true);
    }

    public static User.UserBuilder user() {
        return User.builder()
                .id(1L)
                .fullName("Test Player")
                .mobileNumber(VALID_MOBILE)
                .passwordHash("$2a$10$hashedvalue")
                .mobileVerified(true)
                .active(true)
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now());
    }

    public static OtpVerification.OtpVerificationBuilder otp() {
        return OtpVerification.builder()
                .id(1L)
                .mobileNumber(VALID_MOBILE)
                .otpCode("$2a$10$hashedotp")
                .purpose(OtpPurpose.REGISTRATION)
                .attempts((short) 0)
                .expiresAt(OffsetDateTime.now().plusMinutes(5))
                .used(false)
                .createdAt(OffsetDateTime.now());
    }

    public static SlotReservation.SlotReservationBuilder reservation() {
        return SlotReservation.builder()
                .turfId(1L)
                .slotDate(LocalDate.now().plusDays(1))
                .slotIndex((short) 5)
                .sourceType(ReservationSourceType.BOOKING)
                .sourceId(100L)
                .status(ReservationStatus.ACTIVE)
                .createdAt(OffsetDateTime.now());
    }

    // --- Request DTOs -------------------------------------------------------

    public static CreateBookingRequest createBookingRequest() {
        return new CreateBookingRequest("football-5s", LocalDate.now().plusDays(1),
                5, 1, "Test Player", VALID_MOBILE);
    }

    public static RegisterRequest registerRequest() {
        return new RegisterRequest("Test Player", VALID_MOBILE, VALID_PASSWORD);
    }

    public static UserLoginRequest userLoginRequest() {
        return new UserLoginRequest(VALID_MOBILE, VALID_PASSWORD);
    }

    public static AdminLoginRequest adminLoginRequest() {
        return new AdminLoginRequest(VALID_MOBILE, VALID_PASSWORD);
    }
}
