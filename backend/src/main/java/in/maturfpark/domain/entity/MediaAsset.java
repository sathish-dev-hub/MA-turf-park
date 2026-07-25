package in.maturfpark.domain.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

/**
 * An uploaded image stored as binary (bytea) in Postgres. Referenced by events
 * (poster/banner) and gallery images; served via the media endpoint.
 */
@Entity
@Table(name = "media_assets")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MediaAsset {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(name = "content_type", nullable = false, length = 100)
	private String contentType;

	@Column(name = "file_name", length = 255)
	private String fileName;

	@Column(name = "byte_size", nullable = false)
	private Long byteSize;

	// Plain byte[] maps to Postgres BYTEA (matches the migration). Do NOT annotate
	// with @Lob: that would map to a large-object OID and fail in auto-commit mode.
	@Column(name = "data", nullable = false, columnDefinition = "bytea")
	private byte[] data;

	@Column(name = "created_by")
	private Long createdBy;

	@Column(name = "created_at", nullable = false, updatable = false)
	private OffsetDateTime createdAt;

	@PrePersist
	void onCreate() {
		if (createdAt == null)
			createdAt = OffsetDateTime.now();
	}
}
