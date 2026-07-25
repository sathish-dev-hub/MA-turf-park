package in.maturfpark.service;

import in.maturfpark.domain.entity.Event;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.EventDisplayLocation;
import in.maturfpark.domain.enums.EventStatus;
import in.maturfpark.domain.enums.ReservationSourceType;
import in.maturfpark.domain.repository.EventRepository;
import in.maturfpark.domain.repository.SlotReservationRepository;
import in.maturfpark.dto.request.EventRequest;
import in.maturfpark.dto.response.EventResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.SecurityUtil;
import in.maturfpark.util.DateTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Business logic for tournaments/events: CRUD, publish/unpublish lifecycle,
 * optional slot reservations on the event date, and expiry.
 */
@Service
@RequiredArgsConstructor
public class EventService {

	private final EventRepository eventRepository;
	private final MediaService mediaService;
	private final TurfService turfService;
	private final SlotReservationCoordinator slotReservationCoordinator;
	private final SlotReservationRepository slotReservationRepository;
	private final NotificationService notificationService;
	private final AuditService auditService;

	@Transactional
	public EventResponse create(EventRequest request) {
		validate(request);
		Event event = new Event();
		apply(event, request);
		event.setStatus(EventStatus.DRAFT);
		event.setCreatedBy(SecurityUtil.currentAdminId());
		event = eventRepository.save(event);
		auditService.record("EVENT_CREATE", "Event", event.getId(), Map.of("title", event.getTitle()));
		return toResponse(event);
	}

	@Transactional
	public EventResponse update(Long id, EventRequest request) {
		validate(request);
		Event event = require(id);
		apply(event, request);
		// If a published event's block window changed, re-sync its reservations.
		if (event.getStatus() == EventStatus.PUBLISHED) {
			releaseReservations(event);
			reserveSlots(event);
		}
		event = eventRepository.save(event);
		auditService.record("EVENT_UPDATE", "Event", event.getId(), Map.of("title", event.getTitle()));
		return toResponse(event);
	}

	@Transactional
	public EventResponse publish(Long id) {
		Event event = require(id);
		boolean wasPublished = event.getStatus() == EventStatus.PUBLISHED;
		event.setStatus(EventStatus.PUBLISHED);
		reserveSlots(event);
		event = eventRepository.save(event);
		auditService.record("EVENT_PUBLISH", "Event", event.getId(), Map.of("title", event.getTitle()));
		// Notify registered users only on the first publish (avoids re-spamming on
		// republish); WhatsApp send is logged when the integration is disabled.
		if (!wasPublished) {
			notificationService.broadcastEventPublished(event);
		}
		return toResponse(event);
	}

	@Transactional
	public EventResponse unpublish(Long id) {
		Event event = require(id);
		event.setStatus(EventStatus.DRAFT);
		releaseReservations(event);
		event = eventRepository.save(event);
		auditService.record("EVENT_UNPUBLISH", "Event", event.getId(), Map.of("title", event.getTitle()));
		return toResponse(event);
	}

	@Transactional
	public void delete(Long id) {
		Event event = require(id);
		releaseReservations(event);
		eventRepository.delete(event);
		auditService.record("EVENT_DELETE", "Event", id, Map.of("title", event.getTitle()));
	}

	@Transactional(readOnly = true)
	public List<EventResponse> listAll() {
		return eventRepository.findAllByOrderByEventDateDescIdDesc().stream().map(this::toResponse).toList();
	}

	@Transactional(readOnly = true)
	public EventResponse get(Long id) {
		return toResponse(require(id));
	}

	@Transactional(readOnly = true)
	public List<EventResponse> listActive() {
		return eventRepository.findActive(EventStatus.PUBLISHED, DateTimeUtil.today()).stream().map(this::toResponse)
				.toList();
	}

	/**
	 * Public single-event lookup. Returns the event only when it is currently
	 * active (PUBLISHED and within its display window); DRAFT/EXPIRED or
	 * out-of-window events are hidden as not found so nothing unpublished leaks.
	 */
	@Transactional(readOnly = true)
	public EventResponse getActive(Long id) {
		Event event = require(id);
		LocalDate today = DateTimeUtil.today();
		boolean active = event.getStatus() == EventStatus.PUBLISHED && !event.getDisplayFrom().isAfter(today)
				&& !event.getDisplayUntil().isBefore(today);
		if (!active) {
			throw new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found: " + id);
		}
		return toResponse(event);
	}

	/** Marks published-but-past events EXPIRED and frees their slots. Returns count. */
	@Transactional
	public int expireOverdue() {
		List<Event> overdue = eventRepository.findExpirable(EventStatus.PUBLISHED, DateTimeUtil.today());
		for (Event event : overdue) {
			event.setStatus(EventStatus.EXPIRED);
			releaseReservations(event);
			eventRepository.save(event);
		}
		return overdue.size();
	}

	// ---- helpers ------------------------------------------------------------

	private Event require(Long id) {
		return eventRepository.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.EVENT_NOT_FOUND, "Event not found: " + id));
	}

	private void validate(EventRequest request) {
		if (request.displayFrom().isAfter(request.displayUntil())) {
			throw new ApiException(ErrorCode.EVENT_INVALID_DATES, "displayFrom must be on or before displayUntil.");
		}
		mediaService.requireExists(request.posterMediaId());
		mediaService.requireExists(request.bannerMediaId());
		boolean hasStart = request.blockStartSlot() != null;
		boolean hasEnd = request.blockEndSlot() != null;
		boolean hasTurf = request.blockTurfSlug() != null && !request.blockTurfSlug().isBlank();
		if (hasStart || hasEnd || hasTurf) {
			if (!(hasStart && hasEnd && hasTurf)) {
				throw new ApiException(ErrorCode.EVENT_INVALID_DATES,
						"To block slots, provide turf, start and end together.");
			}
			if (request.blockEndSlot() <= request.blockStartSlot()) {
				throw new ApiException(ErrorCode.EVENT_INVALID_DATES, "block end must be after block start.");
			}
		}
	}

	private void apply(Event event, EventRequest request) {
		event.setTitle(request.title().trim());
		event.setDescription(request.description());
		event.setPosterMediaId(request.posterMediaId());
		event.setBannerMediaId(request.bannerMediaId());
		event.setEventDate(request.eventDate());
		event.setDisplayFrom(request.displayFrom());
		event.setDisplayUntil(request.displayUntil());
		event.setRegistrationLink(request.registrationLink());
		event.setBlockTurfSlug(request.blockTurfSlug());
		event.setBlockStartSlot(request.blockStartSlot() == null ? null : request.blockStartSlot().shortValue());
		event.setBlockEndSlot(request.blockEndSlot() == null ? null : request.blockEndSlot().shortValue());
		Set<EventDisplayLocation> locations = request.displayLocations() == null ? Set.of()
				: request.displayLocations();
		event.setDisplayLocations(new LinkedHashSet<>(locations));
	}

	private void reserveSlots(Event event) {
		if (event.getBlockTurfSlug() == null || event.getBlockStartSlot() == null || event.getBlockEndSlot() == null) {
			return;
		}
		Turf turf = turfService.requireActiveTurf(event.getBlockTurfSlug());
		int startIndex = event.getBlockStartSlot();
		int hours = event.getBlockEndSlot() - event.getBlockStartSlot();
		slotReservationCoordinator.reserve(turf.getId(), event.getEventDate(), startIndex, hours,
				ReservationSourceType.TOURNAMENT, event.getId(),
				"Those slots overlap another reservation and cannot be held for the tournament.");
	}

	private void releaseReservations(Event event) {
		slotReservationRepository.releaseBySource(ReservationSourceType.TOURNAMENT, event.getId());
	}

	private EventResponse toResponse(Event event) {
		return EventResponse.builder().id(event.getId()).title(event.getTitle()).description(event.getDescription())
				.posterMediaId(event.getPosterMediaId()).posterUrl(mediaUrl(event.getPosterMediaId()))
				.bannerMediaId(event.getBannerMediaId()).bannerUrl(mediaUrl(event.getBannerMediaId()))
				.eventDate(event.getEventDate()).displayFrom(event.getDisplayFrom())
				.displayUntil(event.getDisplayUntil()).registrationLink(event.getRegistrationLink())
				.status(event.getStatus()).displayLocations(event.getDisplayLocations())
				.blockTurfSlug(event.getBlockTurfSlug()).blockStartSlot(event.getBlockStartSlot())
				.blockEndSlot(event.getBlockEndSlot()).createdAt(event.getCreatedAt()).updatedAt(event.getUpdatedAt())
				.build();
	}

	private String mediaUrl(Long id) {
		return id == null ? null : "/api/v1/media/" + id;
	}
}
