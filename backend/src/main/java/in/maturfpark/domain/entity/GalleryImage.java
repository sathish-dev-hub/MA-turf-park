package in.maturfpark.domain.entity;

import in.maturfpark.domain.enums.GalleryImageSource;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "gallery_images")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class GalleryImage {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "media_id", nullable = false)
	private Long mediaId;

	@Column(length = 200)
	private String caption;

	@Column(name = "sort_order", nullable = false)
	@Builder.Default
	private Integer sortOrder = 0;

	@Enumerated(EnumType.STRING)
	@Column(nullable = false, length = 20)
	@Builder.Default
	private GalleryImageSource source = GalleryImageSource.MANUAL;

	@Column(name = "event_id")
	private Long eventId;

	@Column(nullable = false)
	@Builder.Default
	private Boolean active = true;

	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null)
			createdAt = OffsetDateTime.now();
	}
}
