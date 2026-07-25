package in.maturfpark.domain.entity;

import in.maturfpark.domain.enums.EventDisplayLocation;
import in.maturfpark.domain.enums.EventStatus;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A tournament / event. When PUBLISHED it can surface on the home page,
 * booking page and gallery (per {@link #displayLocations}) and optionally
 * reserve slots on {@link #eventDate}.
 */
@Entity
@Table(name = "events")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Event {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 160)
	private String title;

	@Column(columnDefinition = "text")
	private String description;

	@Column(name = "poster_media_id")
	private Long posterMediaId;

	@Column(name = "banner_media_id")
	private Long bannerMediaId;

	@Column(name = "event_date", nullable = false)
	private LocalDate eventDate;

	@Column(name = "display_from", nullable = false)
	private LocalDate displayFrom;

	@Column(name = "display_until", nullable = false)
	private LocalDate displayUntil;

	@Column(name = "registration_link", length = 500)
	private String registrationLink;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	@Builder.Default
	private EventStatus status = EventStatus.DRAFT;

	@Column(name = "block_turf_slug", length = 64)
	private String blockTurfSlug;

	@Column(name = "block_start_slot")
	private Short blockStartSlot;

	@Column(name = "block_end_slot")
	private Short blockEndSlot;

	@ElementCollection(fetch = FetchType.EAGER)
	@CollectionTable(name = "event_display_locations", joinColumns = @JoinColumn(name = "event_id"))
	@Column(name = "location", length = 30)
	@Enumerated(EnumType.STRING)
	@Builder.Default
	private Set<EventDisplayLocation> displayLocations = new LinkedHashSet<>();

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	@Column(name = "updated_at", nullable = false)
	private OffsetDateTime updatedAt;

	@PrePersist
	void onCreate() {
		OffsetDateTime now = OffsetDateTime.now();
		if (createdAt == null)
			createdAt = now;
		updatedAt = now;
	}

	@PreUpdate
	void onUpdate() {
		updatedAt = OffsetDateTime.now();
	}
}
