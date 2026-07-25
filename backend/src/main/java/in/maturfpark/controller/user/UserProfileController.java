package in.maturfpark.controller.user;

import in.maturfpark.dto.request.ChangeMobileRequest;
import in.maturfpark.dto.request.UpdateProfileRequest;
import in.maturfpark.dto.request.VerifyMobileChangeRequest;
import in.maturfpark.dto.response.MediaResponse;
import in.maturfpark.dto.response.MessageResponse;
import in.maturfpark.dto.response.UserProfileResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.SecurityUtil;
import in.maturfpark.security.UserPrincipal;
import in.maturfpark.service.MediaService;
import in.maturfpark.service.UserProfileService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Self-service customer profile (secured under /api/v1/user/**, ROLE_USER). A
 * user can only ever read/edit their own profile — the id comes from the JWT,
 * never from the request.
 */
@RestController
@RequestMapping("/api/v1/user")
@RequiredArgsConstructor
public class UserProfileController {

	private final UserProfileService userProfileService;
	private final MediaService mediaService;

	@GetMapping("/profile")
	public UserProfileResponse getProfile() {
		return userProfileService.getProfile(currentUserId());
	}

	@PutMapping("/profile")
	public UserProfileResponse updateProfile(@Valid @RequestBody UpdateProfileRequest request) {
		return userProfileService.updateProfile(currentUserId(), request);
	}

	@PostMapping(value = "/profile/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
	public MediaResponse uploadImage(@RequestParam("file") MultipartFile file) {
		// Uploaded and returned for preview; it is attached to the profile only
		// when the user saves (PUT /profile with the returned id).
		return mediaService.store(file);
	}

	@PostMapping("/change-mobile/send-otp")
	public MessageResponse sendMobileOtp(@Valid @RequestBody ChangeMobileRequest request) {
		userProfileService.changeMobileSendOtp(currentUserId(), request.newMobile());
		return MessageResponse.builder().message("OTP sent to your new WhatsApp number.").build();
	}

	@PostMapping("/change-mobile/verify-otp")
	public UserProfileResponse verifyMobileOtp(@Valid @RequestBody VerifyMobileChangeRequest request) {
		return userProfileService.changeMobileVerifyOtp(currentUserId(), request.newMobile(), request.otp());
	}

	private Long currentUserId() {
		UserPrincipal user = SecurityUtil.currentUser();
		if (user == null) {
			throw new ApiException(ErrorCode.UNAUTHORIZED, "Please sign in to manage your profile.");
		}
		return user.id();
	}
}
