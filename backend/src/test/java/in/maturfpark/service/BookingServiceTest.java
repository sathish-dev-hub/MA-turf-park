package in.maturfpark.service;

import in.maturfpark.domain.entity.ArenaSettings;
import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.BookingSource;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.repository.BookingRepository;
import in.maturfpark.domain.repository.BookingStatusHistoryRepository;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.request.CreateBookingRequest;
import in.maturfpark.dto.request.UpdateBookingStatusRequest;
import in.maturfpark.dto.response.AdminBookingResponse;
import in.maturfpark.dto.response.BookingResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT) // stubs are shared across nested cases
@DisplayName("BookingService")
class BookingServiceTest {

    @Mock private BookingRepository bookingRepository;
    @Mock private BookingStatusHistoryRepository statusHistoryRepository;
    @Mock private SlotReservationRepository slotReservationRepository;
    @Mock private SlotReservationCoordinator slotReservationCoordinator;
    @Mock private TurfRepository turfRepository;
    @Mock private TurfService turfService;
    @Mock private AvailabilityService availabilityService;
    @Mock private PricingService pricingService;
    @Mock private NotificationService notificationService;
    @Mock private ArenaSettingsService arenaSettingsService;
    @Mock private AuditService auditService;

    @InjectMocks
    private BookingService bookingService;

    private Turf turf;

    @BeforeEach
    void setUp() {
        turf = TestFixtures.turf().build();
        when(turfService.requireActiveTurf(anyString())).thenReturn(turf);
        when(turfRepository.findById(1L)).thenReturn(java.util.Optional.of(turf));
        when(arenaSettingsService.get()).thenReturn(
                ArenaSettings.builder().id((short) 1).bookingWindowDays((short) 7)
                        .whatsappNumber("918524940394").build());
        when(pricingService.resolveHourlyRate(anyLong(), any())).thenReturn(TestFixtures.WEEKDAY_RATE);
        when(bookingRepository.save(any(Booking.class))).thenAnswer(inv -> {
            Booking b = inv.getArgument(0);
            if (b.getId() == null) b.setId(100L);
            return b;
        });
        when(notificationService.logBookingNotification(any(), any())).thenReturn("https://wa.me/91...");
    }

    @Nested
    @DisplayName("createBooking")
    class CreateBooking {

        @Test
        @DisplayName("persists a PENDING booking, reserves slots and returns a mapped response")
        void createsBookingSuccessfully() {
            when(bookingRepository.existsByBookingCode(anyString())).thenReturn(false);
            CreateBookingRequest request = TestFixtures.createBookingRequest();

            BookingResponse response = bookingService.createBooking(request, BookingSource.WEB);

            assertThat(response.turfId()).isEqualTo("football-5s");
            assertThat(response.status()).isEqualTo("Pending");
            assertThat(response.totalAmount()).isEqualByComparingTo("800.00");
            assertThat(response.whatsappUrl()).isEqualTo("https://wa.me/91...");
            assertThat(response.id()).matches("^BK-\\d{6}$");

            verify(availabilityService).assertRangeAvailable(eq(1L), eq(request.date()), eq(5), eq(1));
            verify(slotReservationCoordinator).reserve(eq(1L), eq(request.date()), eq(5), eq(1),
                    eq(ReservationSourceType.BOOKING), anyLong(), anyString());
            verify(statusHistoryRepository).save(any());
        }

        @Test
        @DisplayName("total amount is rate multiplied by duration")
        void computesTotalFromRateAndHours() {
            when(bookingRepository.existsByBookingCode(anyString())).thenReturn(false);
            when(pricingService.resolveHourlyRate(anyLong(), any())).thenReturn(new BigDecimal("500.00"));
            CreateBookingRequest request = new CreateBookingRequest(
                    "football-5s", LocalDate.now().plusDays(1), 5, 3, "Player", TestFixtures.VALID_MOBILE);

            BookingResponse response = bookingService.createBooking(request, BookingSource.WEB);

            assertThat(response.totalAmount()).isEqualByComparingTo("1500.00");
        }

        @Test
        @DisplayName("rejects a booking date in the past")
        void rejectsPastDate() {
            CreateBookingRequest request = new CreateBookingRequest(
                    "football-5s", LocalDate.now().minusDays(1), 5, 1, "Player", TestFixtures.VALID_MOBILE);

            assertThatThrownBy(() -> bookingService.createBooking(request, BookingSource.WEB))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.DATE_IN_PAST);
            verify(bookingRepository, never()).save(any());
        }

        @Test
        @DisplayName("rejects a booking beyond the booking window")
        void rejectsDateBeyondWindow() {
            CreateBookingRequest request = new CreateBookingRequest(
                    "football-5s", LocalDate.now().plusDays(30), 5, 1, "Player", TestFixtures.VALID_MOBILE);

            assertThatThrownBy(() -> bookingService.createBooking(request, BookingSource.WEB))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.DATE_OUT_OF_RANGE);
            verify(bookingRepository, never()).save(any());
        }

        @Test
        @DisplayName("propagates SLOT_UNAVAILABLE from the availability pre-check (double-booking)")
        void rejectsUnavailableSlotUpFront() {
            doThrow(new ApiException(ErrorCode.SLOT_UNAVAILABLE, "taken"))
                    .when(availabilityService).assertRangeAvailable(anyLong(), any(), anyInt(), anyInt());

            assertThatThrownBy(() -> bookingService.createBooking(
                    TestFixtures.createBookingRequest(), BookingSource.WEB))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.SLOT_UNAVAILABLE);
            verify(bookingRepository, never()).save(any());
        }

        @Test
        @DisplayName("propagates SLOT_UNAVAILABLE from the reservation insert (lost race)")
        void rejectsWhenReservationRaceLost() {
            when(bookingRepository.existsByBookingCode(anyString())).thenReturn(false);
            doThrow(new ApiException(ErrorCode.SLOT_UNAVAILABLE, "race"))
                    .when(slotReservationCoordinator).reserve(anyLong(), any(), anyInt(), anyInt(), any(), anyLong(), anyString());

            assertThatThrownBy(() -> bookingService.createBooking(
                    TestFixtures.createBookingRequest(), BookingSource.WEB))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.SLOT_UNAVAILABLE);
        }
    }

    @Nested
    @DisplayName("booking code generation")
    class CodeGeneration {

        @Test
        @DisplayName("retries until a unique code is found")
        void retriesUntilUnique() {
            when(bookingRepository.existsByBookingCode(anyString())).thenReturn(true, true, false);

            bookingService.createBooking(TestFixtures.createBookingRequest(), BookingSource.WEB);

            verify(bookingRepository, times(3)).existsByBookingCode(anyString());
        }

        @Test
        @DisplayName("throws INTERNAL_ERROR after exhausting retry attempts")
        void throwsWhenCodeSpaceExhausted() {
            when(bookingRepository.existsByBookingCode(anyString())).thenReturn(true);

            ApiException ex = catchThrowableOfType(
                    () -> bookingService.createBooking(TestFixtures.createBookingRequest(), BookingSource.WEB),
                    ApiException.class);

            assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.INTERNAL_ERROR);
            verify(bookingRepository, times(10)).existsByBookingCode(anyString());
            verify(bookingRepository, never()).save(any());
        }
    }

    @Nested
    @DisplayName("updateStatus")
    class UpdateStatus {

        @BeforeEach
        void stubHistory() {
            when(statusHistoryRepository.findByBookingIdOrderByChangedAtAsc(anyLong())).thenReturn(List.of());
        }

        @Test
        @DisplayName("PENDING -> CONFIRMED is allowed and records history + audit")
        void confirmsPendingBooking() {
            Booking booking = TestFixtures.booking().status(BookingStatus.PENDING).build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            AdminBookingResponse response = bookingService.updateStatus(
                    100L, new UpdateBookingStatusRequest(BookingStatus.CONFIRMED, "ok"));

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
            assertThat(response.status()).isEqualTo("CONFIRMED");
            verify(statusHistoryRepository).save(any());
            verify(auditService).record(eq("BOOKING_STATUS_CHANGE"), eq("Booking"), eq(100L), any());
            verify(slotReservationRepository, never()).releaseBySource(any(), anyLong());
        }

        @Test
        @DisplayName("PENDING -> CANCELLED releases the reserved slots and stamps cancelledAt")
        void cancellingReleasesSlots() {
            Booking booking = TestFixtures.booking().status(BookingStatus.PENDING).build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            bookingService.updateStatus(100L, new UpdateBookingStatusRequest(BookingStatus.CANCELLED, "no show"));

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
            assertThat(booking.getCancelledAt()).isNotNull();
            verify(slotReservationRepository).releaseBySource(ReservationSourceType.BOOKING, 100L);
        }

        @Test
        @DisplayName("rejects an illegal transition (CONFIRMED -> PENDING)")
        void rejectsIllegalTransition() {
            Booking booking = TestFixtures.booking().status(BookingStatus.CONFIRMED).build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            assertThatThrownBy(() -> bookingService.updateStatus(
                    100L, new UpdateBookingStatusRequest(BookingStatus.PENDING, null)))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        @DisplayName("rejects a no-op transition to the same status")
        void rejectsSameStatusTransition() {
            Booking booking = TestFixtures.booking().status(BookingStatus.PENDING).build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            assertThatThrownBy(() -> bookingService.updateStatus(
                    100L, new UpdateBookingStatusRequest(BookingStatus.PENDING, null)))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        @DisplayName("rejects any transition out of a terminal status (REJECTED)")
        void rejectsTransitionFromTerminal() {
            Booking booking = TestFixtures.booking().status(BookingStatus.REJECTED).build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            assertThatThrownBy(() -> bookingService.updateStatus(
                    100L, new UpdateBookingStatusRequest(BookingStatus.CONFIRMED, null)))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        @DisplayName("throws BOOKING_NOT_FOUND for an unknown id")
        void throwsWhenBookingMissing() {
            when(bookingRepository.findById(999L)).thenReturn(java.util.Optional.empty());

            assertThatThrownBy(() -> bookingService.updateStatus(
                    999L, new UpdateBookingStatusRequest(BookingStatus.CONFIRMED, null)))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.BOOKING_NOT_FOUND);
        }

        @Test
        @DisplayName("approve() confirms the booking")
        void approveConfirms() {
            Booking booking = TestFixtures.booking().status(BookingStatus.PENDING).build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            bookingService.approve(100L, "approved");

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CONFIRMED);
        }

        @Test
        @DisplayName("reject() rejects the booking and releases slots")
        void rejectReleases() {
            Booking booking = TestFixtures.booking().status(BookingStatus.PENDING).build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            bookingService.reject(100L, "declined");

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.REJECTED);
            verify(slotReservationRepository).releaseBySource(ReservationSourceType.BOOKING, 100L);
        }
    }

    @Nested
    @DisplayName("cancelOwnBooking")
    class CancelOwnBooking {

        @Test
        @DisplayName("cancels an owned future booking and releases slots")
        void cancelsOwnedFutureBooking() {
            Booking booking = TestFixtures.booking()
                    .status(BookingStatus.CONFIRMED)
                    .bookingDate(LocalDate.now().plusDays(2))
                    .build();
            when(bookingRepository.findByBookingCode("BK-123456")).thenReturn(java.util.Optional.of(booking));

            BookingResponse response = bookingService.cancelOwnBooking(TestFixtures.VALID_MOBILE, "BK-123456");

            assertThat(booking.getStatus()).isEqualTo(BookingStatus.CANCELLED);
            assertThat(response.status()).isEqualTo("Cancelled");
            verify(slotReservationRepository).releaseBySource(ReservationSourceType.BOOKING, 100L);
        }

        @Test
        @DisplayName("rejects cancelling someone else's booking (FORBIDDEN)")
        void rejectsForeignBooking() {
            Booking booking = TestFixtures.booking()
                    .customerMobile("9000000000")
                    .bookingDate(LocalDate.now().plusDays(2))
                    .build();
            when(bookingRepository.findByBookingCode("BK-123456")).thenReturn(java.util.Optional.of(booking));

            assertThatThrownBy(() -> bookingService.cancelOwnBooking(TestFixtures.VALID_MOBILE, "BK-123456"))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.FORBIDDEN);
        }

        @Test
        @DisplayName("rejects cancelling a booking that is not PENDING/CONFIRMED")
        void rejectsWrongStatus() {
            Booking booking = TestFixtures.booking()
                    .status(BookingStatus.CANCELLED)
                    .bookingDate(LocalDate.now().plusDays(2))
                    .build();
            when(bookingRepository.findByBookingCode("BK-123456")).thenReturn(java.util.Optional.of(booking));

            assertThatThrownBy(() -> bookingService.cancelOwnBooking(TestFixtures.VALID_MOBILE, "BK-123456"))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
        }

        @Test
        @DisplayName("rejects cancelling within the 2-hour cutoff (past-dated slot)")
        void rejectsWithinCutoff() {
            Booking booking = TestFixtures.booking()
                    .status(BookingStatus.CONFIRMED)
                    .bookingDate(LocalDate.now().minusDays(1))
                    .build();
            when(bookingRepository.findByBookingCode("BK-123456")).thenReturn(java.util.Optional.of(booking));

            assertThatThrownBy(() -> bookingService.cancelOwnBooking(TestFixtures.VALID_MOBILE, "BK-123456"))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION);
            verify(slotReservationRepository, never()).releaseBySource(any(), anyLong());
        }
    }

    @Nested
    @DisplayName("queries")
    class Queries {

        @Test
        @DisplayName("getByCode returns the mapped booking")
        void getByCodeReturnsBooking() {
            Booking booking = TestFixtures.booking().build();
            when(bookingRepository.findByBookingCode("BK-123456")).thenReturn(java.util.Optional.of(booking));

            BookingResponse response = bookingService.getByCode("BK-123456");

            assertThat(response.turfId()).isEqualTo("football-5s");
        }

        @Test
        @DisplayName("getByCode throws BOOKING_NOT_FOUND when missing")
        void getByCodeThrowsWhenMissing() {
            when(bookingRepository.findByBookingCode("NOPE")).thenReturn(java.util.Optional.empty());

            assertThatThrownBy(() -> bookingService.getByCode("NOPE"))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.BOOKING_NOT_FOUND);
        }

        @Test
        @DisplayName("listForMobile batches turf lookups and maps every booking")
        void listForMobileMapsAll() {
            List<Booking> bookings = List.of(
                    TestFixtures.booking().id(1L).build(),
                    TestFixtures.booking().id(2L).build());
            when(bookingRepository.findByCustomerMobileOrderByBookingDateDescStartSlotIndexDesc(TestFixtures.VALID_MOBILE))
                    .thenReturn(bookings);
            when(turfRepository.findAllById(any())).thenReturn(List.of(turf));

            List<BookingResponse> responses = bookingService.listForMobile(TestFixtures.VALID_MOBILE);

            assertThat(responses).hasSize(2);
            assertThat(responses).allSatisfy(r -> assertThat(r.turfId()).isEqualTo("football-5s"));
        }

        @Test
        @DisplayName("search maps a page of bookings with resolved turf names")
        void searchMapsPage() {
            Page<Booking> page = new PageImpl<>(List.of(TestFixtures.booking().build()));
            when(turfRepository.findBySlug("football-5s")).thenReturn(java.util.Optional.of(turf));
            when(bookingRepository.findAll(any(Specification.class), any(PageRequest.class))).thenReturn(page);
            when(turfRepository.findAllById(any())).thenReturn(List.of(turf));

            Page<AdminBookingResponse> result = bookingService.search(
                    "football-5s", BookingStatus.PENDING, "player", null, null, PageRequest.of(0, 20));

            assertThat(result.getContent()).hasSize(1);
            assertThat(result.getContent().get(0).turfName()).isEqualTo("Football 5s Arena");
        }
    }

    @Nested
    @DisplayName("deleteBooking")
    class DeleteBooking {

        @Test
        @DisplayName("releases slots, deletes the row and writes an audit entry")
        void deletesBooking() {
            Booking booking = TestFixtures.booking().build();
            when(bookingRepository.findById(100L)).thenReturn(java.util.Optional.of(booking));

            bookingService.deleteBooking(100L);

            verify(slotReservationRepository).releaseBySource(ReservationSourceType.BOOKING, 100L);
            verify(bookingRepository).delete(booking);
            verify(auditService).record(eq("BOOKING_DELETE"), eq("Booking"), eq(100L), any());
        }

        @Test
        @DisplayName("throws BOOKING_NOT_FOUND when the booking does not exist")
        void throwsWhenMissing() {
            when(bookingRepository.findById(404L)).thenReturn(java.util.Optional.empty());

            assertThatThrownBy(() -> bookingService.deleteBooking(404L))
                    .isInstanceOf(ApiException.class)
                    .extracting(e -> ((ApiException) e).getErrorCode())
                    .isEqualTo(ErrorCode.BOOKING_NOT_FOUND);
        }
    }
}
