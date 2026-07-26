package in.maturfpark.service;

import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.BookingStatusHistory;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.BookingSource;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.domain.enums.PaymentStatus;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.repository.BookingRepository;
import in.maturfpark.domain.repository.BookingStatusHistoryRepository;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.mapper.BookingMapper;
import in.maturfpark.dto.request.CreateBookingRequest;
import in.maturfpark.dto.request.UpdateBookingStatusRequest;
import in.maturfpark.dto.response.AdminBookingResponse;
import in.maturfpark.dto.response.BookingResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.SecurityUtil;
import in.maturfpark.util.BookingCodeGenerator;
import in.maturfpark.util.DateTimeUtil;
import in.maturfpark.util.SlotTimeUtil;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class BookingService {

	private static final int MAX_CODE_ATTEMPTS = 10;

	private static final Map<BookingStatus, Set<BookingStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(Map.of(
			BookingStatus.PENDING, Set.of(BookingStatus.CONFIRMED, BookingStatus.REJECTED, BookingStatus.CANCELLED),
			BookingStatus.CONFIRMED, Set.of(BookingStatus.CANCELLED), BookingStatus.REJECTED, Set.of(),
			BookingStatus.CANCELLED, Set.of()));

	/** Terminal statuses that free up the reserved slots. */
	private static final Set<BookingStatus> RELEASING_STATUSES = Set.of(BookingStatus.CANCELLED,
			BookingStatus.REJECTED);

	private final BookingRepository bookingRepository;
	private final BookingStatusHistoryRepository statusHistoryRepository;
	private final SlotReservationRepository slotReservationRepository;
	private final SlotReservationCoordinator slotReservationCoordinator;
	private final TurfRepository turfRepository;
	private final TurfService turfService;
	private final AvailabilityService availabilityService;
	private final PricingService pricingService;
	private final NotificationService notificationService;
	private final ArenaSettingsService arenaSettingsService;
	private final AuditService auditService;

	@Transactional
	public BookingResponse createBooking(CreateBookingRequest request, BookingSource source) {
		Turf turf = turfService.requireActiveTurf(request.turfId());
		validateBookingWindow(request.date());
		int startIndex = request.startSlotIndex();
		int hours = request.hours();

		availabilityService.assertRangeAvailable(turf.getId(), request.date(), startIndex, hours);

		BigDecimal rate = pricingService.resolveHourlyRate(turf.getId(), request.date());
		BigDecimal total = rate.multiply(BigDecimal.valueOf(hours));

		Booking booking = Booking.builder().bookingCode(generateUniqueCode()).turfId(turf.getId())
				.customerName(request.name().trim()).customerMobile(request.mobile()).bookingDate(request.date())
				.startSlotIndex((short) startIndex).durationHours((short) hours).hourlyRate(rate).totalAmount(total)
				.status(BookingStatus.PENDING).paymentStatus(PaymentStatus.UNPAID).source(source).build();
		booking = bookingRepository.save(booking);

		persistReservations(turf.getId(), request.date(), startIndex, hours, booking.getId());
		recordHistory(booking.getId(), null, BookingStatus.PENDING, "Booking created");

		String whatsappUrl = notificationService.logBookingNotification(booking, turf);
		return BookingMapper.toPublicResponse(booking, turf, whatsappUrl);
	}

	@Transactional(readOnly = true)
	public BookingResponse getByCode(String bookingCode) {
		Booking booking = bookingRepository.findByBookingCode(bookingCode)
				.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found: " + bookingCode));
		Turf turf = turfRepository.findById(booking.getTurfId()).orElse(null);
		return BookingMapper.toPublicResponse(booking, turf, null);
	}

	@Transactional
	public AdminBookingResponse updateStatus(Long bookingId, UpdateBookingStatusRequest request) {
		Booking booking = bookingRepository.findById(bookingId)
				.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found: " + bookingId));

		BookingStatus from = booking.getStatus();
		BookingStatus to = request.status();
		if (from == to || !ALLOWED_TRANSITIONS.getOrDefault(from, Set.of()).contains(to)) {
			throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION,
					"Cannot change booking from " + from + " to " + to);
		}

		booking.setStatus(to);
		if (RELEASING_STATUSES.contains(to)) {
			booking.setCancelledAt(OffsetDateTime.now());
			slotReservationRepository.releaseBySource(ReservationSourceType.BOOKING, booking.getId());
		}
		bookingRepository.save(booking);

		recordHistory(booking.getId(), from, to, request.reason());
		auditService.record("BOOKING_STATUS_CHANGE", "Booking", booking.getId(),
				Map.of("from", from.name(), "to", to.name()));

		return toAdminResponse(booking);
	}

	@Transactional
	public AdminBookingResponse approve(Long bookingId, String reason) {
		return updateStatus(bookingId, new UpdateBookingStatusRequest(BookingStatus.CONFIRMED, reason));
	}

	@Transactional
	public AdminBookingResponse reject(Long bookingId, String reason) {
		return updateStatus(bookingId, new UpdateBookingStatusRequest(BookingStatus.REJECTED, reason));
	}

	/** Minimum lead time (hours) a customer must leave before self-cancelling. */
	private static final int CUSTOMER_CANCEL_MIN_HOURS = 2;

	/**
	 * Customer self-service cancellation. Verifies ownership (mobile), that the
	 * booking is still cancellable, and that more than
	 * {@value #CUSTOMER_CANCEL_MIN_HOURS} hours remain before the slot starts.
	 */
	@Transactional
	public BookingResponse cancelOwnBooking(String mobile, String bookingCode) {
		Booking booking = bookingRepository.findByBookingCode(bookingCode)
				.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found: " + bookingCode));

		if (!booking.getCustomerMobile().equals(mobile)) {
			throw new ApiException(ErrorCode.FORBIDDEN, "You can only cancel your own bookings.");
		}

		BookingStatus from = booking.getStatus();
		if (from != BookingStatus.PENDING && from != BookingStatus.CONFIRMED) {
			throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION,
					"Only pending or confirmed bookings can be cancelled.");
		}

		LocalDateTime slotStart = booking.getBookingDate()
				.atTime(SlotTimeUtil.OPEN_HOUR_24 + booking.getStartSlotIndex(), 0);
		LocalDateTime cutoff = LocalDateTime.now(DateTimeUtil.IST).plusHours(CUSTOMER_CANCEL_MIN_HOURS);
		if (!slotStart.isAfter(cutoff)) {
			throw new ApiException(ErrorCode.INVALID_STATUS_TRANSITION, "Bookings can only be cancelled more than "
					+ CUSTOMER_CANCEL_MIN_HOURS + " hours before the start time.");
		}

		booking.setStatus(BookingStatus.CANCELLED);
		booking.setCancelledAt(OffsetDateTime.now());
		slotReservationRepository.releaseBySource(ReservationSourceType.BOOKING, booking.getId());
		bookingRepository.save(booking);

		recordHistory(booking.getId(), from, BookingStatus.CANCELLED, "Cancelled by customer");
		auditService.record("BOOKING_CUSTOMER_CANCEL", "Booking", booking.getId(),
				Map.of("code", booking.getBookingCode()));

		Turf turf = turfRepository.findById(booking.getTurfId()).orElse(null);
		return BookingMapper.toPublicResponse(booking, turf, null);
	}

	/** Live tracking: all bookings for a customer's mobile, newest slot first. */
	@Transactional(readOnly = true)
	public List<BookingResponse> listForMobile(String mobile) {
		List<Booking> bookings = bookingRepository.findByCustomerMobileOrderByBookingDateDescStartSlotIndexDesc(mobile);
		Map<Long, Turf> turfCache = turfCacheFor(bookings);
		return bookings.stream()
				.map(b -> BookingMapper.toPublicResponse(b, turfCache.get(b.getTurfId()), null, adminCommentFor(b)))
				.toList();
	}

	/** Latest status-change note, surfaced to the customer only for rejections. */
	private String adminCommentFor(Booking booking) {
		if (booking.getStatus() != BookingStatus.REJECTED) {
			return null;
		}
		return statusHistoryRepository.findTopByBookingIdOrderByChangedAtDesc(booking.getId())
				.map(BookingStatusHistory::getReason).orElse(null);
	}

	@Transactional
	public void deleteBooking(Long bookingId) {
		Booking booking = bookingRepository.findById(bookingId)
				.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found: " + bookingId));
		slotReservationRepository.releaseBySource(ReservationSourceType.BOOKING, booking.getId());
		bookingRepository.delete(booking);
		auditService.record("BOOKING_DELETE", "Booking", bookingId, Map.of("code", booking.getBookingCode()));
	}

	@Transactional(readOnly = true)
	public AdminBookingResponse getAdminBooking(Long bookingId) {
		Booking booking = bookingRepository.findById(bookingId)
				.orElseThrow(() -> new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking not found: " + bookingId));
		return toAdminResponse(booking);
	}

	@Transactional(readOnly = true)
	public Page<AdminBookingResponse> search(String turfSlug, BookingStatus status, String query, LocalDate dateFrom,
			LocalDate dateTo, Pageable pageable) {
		Long turfId = null;
		if (turfSlug != null && !turfSlug.isBlank()) {
			turfId = turfRepository.findBySlug(turfSlug).map(Turf::getId).orElse(-1L);
		}
		Specification<Booking> spec = buildSpec(turfId, status, query, dateFrom, dateTo);
		Page<Booking> page = bookingRepository.findAll(spec, pageable);
		Map<Long, Turf> turfCache = turfCacheFor(page.getContent());
		Map<Long, String> rejectReasons = latestRejectReasons(page.getContent());

		return page.map(b -> BookingMapper.toAdminResponse(b, turfCache.get(b.getTurfId()), List.of(),
				rejectReasons.get(b.getId())));
	}

	/** Batch-load the latest rejection reason for the rejected bookings on a page (avoids N+1). */
	private Map<Long, String> latestRejectReasons(List<Booking> bookings) {
		List<Long> rejectedIds = bookings.stream().filter(b -> b.getStatus() == BookingStatus.REJECTED)
				.map(Booking::getId).toList();
		if (rejectedIds.isEmpty()) {
			return Map.of();
		}
		Map<Long, String> reasons = new HashMap<>();
		for (BookingStatusHistory h : statusHistoryRepository
				.findByBookingIdInAndToStatusOrderByChangedAtDesc(rejectedIds, BookingStatus.REJECTED)) {
			// ordered newest-first, so the first entry per booking is the latest rejection.
			reasons.putIfAbsent(h.getBookingId(), h.getReason());
		}
		return reasons;
	}

	private Map<Long, Turf> turfCacheFor(List<Booking> bookings) {
		List<Long> turfIds = bookings.stream().map(Booking::getTurfId).distinct().toList();
		return turfRepository.findAllById(turfIds).stream().collect(Collectors.toMap(Turf::getId, t -> t));
	}

	private Specification<Booking> buildSpec(Long turfId, BookingStatus status, String query, LocalDate dateFrom,
			LocalDate dateTo) {
		return (root, cq, cb) -> {
			List<Predicate> predicates = new ArrayList<>();
			if (turfId != null) {
				predicates.add(cb.equal(root.get("turfId"), turfId));
			}
			if (status != null) {
				predicates.add(cb.equal(root.get("status"), status));
			}
			if (dateFrom != null) {
				predicates.add(cb.greaterThanOrEqualTo(root.get("bookingDate"), dateFrom));
			}
			if (dateTo != null) {
				predicates.add(cb.lessThanOrEqualTo(root.get("bookingDate"), dateTo));
			}
			if (query != null && !query.isBlank()) {
				String like = "%" + query.trim().toLowerCase() + "%";
				predicates.add(cb.or(cb.like(cb.lower(root.get("customerName")), like),
						cb.like(cb.lower(root.get("customerMobile")), like),
						cb.like(cb.lower(root.get("bookingCode")), like)));
			}
			return cb.and(predicates.toArray(new Predicate[0]));
		};
	}

	private AdminBookingResponse toAdminResponse(Booking booking) {
		Turf turf = turfRepository.findById(booking.getTurfId()).orElse(null);
		List<BookingStatusHistory> history = statusHistoryRepository
				.findByBookingIdOrderByChangedAtAsc(booking.getId());
		return BookingMapper.toAdminResponse(booking, turf, history);
	}

	private void validateBookingWindow(LocalDate date) {
		LocalDate today = DateTimeUtil.today();
		if (date.isBefore(today)) {
			throw new ApiException(ErrorCode.DATE_IN_PAST, "Booking date cannot be in the past.");
		}
		int windowDays = arenaSettingsService.get().getBookingWindowDays();
		if (date.isAfter(today.plusDays(windowDays))) {
			throw new ApiException(ErrorCode.DATE_OUT_OF_RANGE,
					"Bookings are only allowed up to " + windowDays + " days ahead.");
		}
	}

	private void persistReservations(Long turfId, LocalDate date, int startIndex, int hours, Long bookingId) {
		slotReservationCoordinator.reserve(turfId, date, startIndex, hours, ReservationSourceType.BOOKING, bookingId,
				"One or more slots were just booked by someone else. Please pick another slot.");
	}

	private void recordHistory(Long bookingId, BookingStatus from, BookingStatus to, String reason) {
		BookingStatusHistory history = BookingStatusHistory.builder().bookingId(bookingId).fromStatus(from).toStatus(to)
				.changedBy(SecurityUtil.currentAdminId()).reason(reason).build();
		statusHistoryRepository.save(history);
	}

	private String generateUniqueCode() {
		for (int i = 0; i < MAX_CODE_ATTEMPTS; i++) {
			String code = BookingCodeGenerator.generate();
			if (!bookingRepository.existsByBookingCode(code)) {
				return code;
			}
		}
		throw new ApiException(ErrorCode.INTERNAL_ERROR, "Could not generate a unique booking code. Please try again.");
	}
}
