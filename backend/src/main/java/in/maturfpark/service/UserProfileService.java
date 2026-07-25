package in.maturfpark.service;

import in.maturfpark.domain.entity.Booking;
import in.maturfpark.domain.entity.User;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.domain.repository.BookingRepository;
import in.maturfpark.domain.repository.UserRepository;
import in.maturfpark.dto.request.UpdateProfileRequest;
import in.maturfpark.dto.response.UserProfileResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.util.DateTimeUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * Self-service profile for the logged-in customer: view + edit name/photo and
 * OTP-verified mobile changes. All methods act on the authenticated user's id.
 */
@Service
@RequiredArgsConstructor
public class UserProfileService {

	private final UserRepository userRepository;
	private final BookingRepository bookingRepository;
	private final MediaService mediaService;
	private final OtpService otpService;

	@Transactional(readOnly = true)
	public UserProfileResponse getProfile(Long userId) {
		return toResponse(require(userId));
	}

	@Transactional
	public UserProfileResponse updateProfile(Long userId, UpdateProfileRequest request) {
		User user = require(userId);
		if (request.profileImageId() != null) {
			mediaService.requireExists(request.profileImageId());
		}
		user.setFullName(request.fullName().trim());
		user.setProfileImageId(request.profileImageId());
		userRepository.save(user);
		return toResponse(user);
	}

	/** Step 1: validate the new number is free and send an OTP to it. */
	@Transactional
	public void changeMobileSendOtp(Long userId, String rawNewMobile) {
		User user = require(userId);
		String newMobile = rawNewMobile.trim();
		if (newMobile.equals(user.getMobileNumber())) {
			throw new ApiException(ErrorCode.MOBILE_ALREADY_EXISTS, "This is already your mobile number.");
		}
		if (userRepository.existsByMobileNumber(newMobile)) {
			throw new ApiException(ErrorCode.MOBILE_ALREADY_EXISTS);
		}
		otpService.generateAndSend(newMobile, OtpPurpose.MOBILE_CHANGE);
	}

	/** Step 2: verify the OTP and switch the number (only on success). */
	@Transactional
	public UserProfileResponse changeMobileVerifyOtp(Long userId, String rawNewMobile, String otp) {
		User user = require(userId);
		String newMobile = rawNewMobile.trim();
		if (userRepository.existsByMobileNumber(newMobile)) {
			throw new ApiException(ErrorCode.MOBILE_ALREADY_EXISTS);
		}
		OtpService.ensureSuccess(otpService.verify(newMobile, OtpPurpose.MOBILE_CHANGE, otp));
		user.setMobileNumber(newMobile);
		user.setMobileVerified(true);
		userRepository.save(user);
		return toResponse(user);
	}

	private User require(Long userId) {
		return userRepository.findById(userId)
				.orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND, "User not found: " + userId));
	}

	private UserProfileResponse toResponse(User user) {
		List<Booking> bookings = bookingRepository
				.findByCustomerMobileOrderByBookingDateDescStartSlotIndexDesc(user.getMobileNumber());
		LocalDate today = DateTimeUtil.today();
		long upcoming = bookings.stream()
				.filter(b -> !b.getBookingDate().isBefore(today)
						&& (b.getStatus() == BookingStatus.PENDING || b.getStatus() == BookingStatus.CONFIRMED))
				.count();
		LocalDate lastDate = bookings.isEmpty() ? null : bookings.get(0).getBookingDate();

		return UserProfileResponse.builder().id(user.getId()).fullName(user.getFullName())
				.mobileNumber(user.getMobileNumber()).mobileVerified(Boolean.TRUE.equals(user.getMobileVerified()))
				.profileImageId(user.getProfileImageId())
				.profileImageUrl(user.getProfileImageId() == null ? null : "/api/v1/media/" + user.getProfileImageId())
				.memberSince(user.getCreatedAt()).totalBookings(bookings.size()).lastBookingDate(lastDate)
				.upcomingBookings(upcoming).build();
	}
}
