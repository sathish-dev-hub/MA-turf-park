package in.maturfpark.service;

import in.maturfpark.domain.entity.User;
import in.maturfpark.domain.repository.UserRepository;
import in.maturfpark.dto.response.AdminUserResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

/** Admin-facing customer management: listing and activation toggles. */
@Service
@RequiredArgsConstructor
public class AdminUserService {

	private final UserRepository userRepository;
	private final AuditService auditService;

	@Transactional(readOnly = true)
	public Page<AdminUserResponse> list(Pageable pageable) {
		return userRepository.findAllByOrderByCreatedAtDesc(pageable).map(this::toResponse);
	}

	@Transactional
	public AdminUserResponse setActive(Long id, boolean active) {
		User user = userRepository.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND, "User not found: " + id));
		user.setActive(active);
		userRepository.save(user);
		auditService.record(active ? "USER_ACTIVATE" : "USER_DEACTIVATE", "User", id,
				Map.of("mobile", user.getMobileNumber()));
		return toResponse(user);
	}

	private AdminUserResponse toResponse(User user) {
		return AdminUserResponse.builder().id(user.getId()).fullName(user.getFullName())
				.mobileNumber(user.getMobileNumber()).email(user.getEmail())
				.mobileVerified(Boolean.TRUE.equals(user.getMobileVerified()))
				.active(Boolean.TRUE.equals(user.getActive())).lastLoginAt(user.getLastLoginAt())
				.createdAt(user.getCreatedAt()).build();
	}
}
