package in.maturfpark.exception;

import org.springframework.http.HttpStatus;

public enum ErrorCode {

    TURF_NOT_FOUND(HttpStatus.NOT_FOUND, "Turf not found"),
    BOOKING_NOT_FOUND(HttpStatus.NOT_FOUND, "Booking not found"),
    SLOT_BLOCK_NOT_FOUND(HttpStatus.NOT_FOUND, "Slot block not found"),

    DATE_IN_PAST(HttpStatus.BAD_REQUEST, "Booking date cannot be in the past"),
    DATE_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "Booking date is outside the allowed window"),
    INVALID_DURATION(HttpStatus.BAD_REQUEST, "Invalid booking duration"),
    SLOT_OUT_OF_RANGE(HttpStatus.BAD_REQUEST, "Slot range exceeds arena hours"),
    INVALID_NAME(HttpStatus.BAD_REQUEST, "Customer name is invalid"),
    INVALID_MOBILE(HttpStatus.BAD_REQUEST, "Mobile number is invalid"),
    INVALID_STATUS_TRANSITION(HttpStatus.BAD_REQUEST, "Invalid booking status transition"),
    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Validation failed"),

    SLOT_UNAVAILABLE(HttpStatus.CONFLICT, "One or more slots are already reserved"),
    DUPLICATE_BOOKING(HttpStatus.CONFLICT, "A booking already exists for these details"),

    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "Invalid credentials"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "Access denied"),

    // User authentication / OTP
    USER_NOT_FOUND(HttpStatus.NOT_FOUND, "User not found"),
    EMAIL_ALREADY_EXISTS(HttpStatus.CONFLICT, "Email is already registered"),
    MOBILE_ALREADY_EXISTS(HttpStatus.CONFLICT, "Mobile number is already registered"),
    PASSWORD_MISMATCH(HttpStatus.BAD_REQUEST, "Passwords do not match"),
    MOBILE_NOT_VERIFIED(HttpStatus.FORBIDDEN, "Mobile number is not verified"),
    MOBILE_ALREADY_VERIFIED(HttpStatus.CONFLICT, "Mobile number is already verified"),
    OTP_NOT_FOUND(HttpStatus.BAD_REQUEST, "No active OTP found. Please request a new one"),
    OTP_INVALID(HttpStatus.BAD_REQUEST, "Invalid OTP"),
    OTP_EXPIRED(HttpStatus.BAD_REQUEST, "OTP has expired. Please request a new one"),
    OTP_MAX_ATTEMPTS(HttpStatus.TOO_MANY_REQUESTS, "Maximum OTP attempts exceeded. Please request a new one"),
    OTP_RESEND_TOO_SOON(HttpStatus.TOO_MANY_REQUESTS, "Please wait before requesting another OTP"),
    WHATSAPP_SEND_FAILED(HttpStatus.BAD_GATEWAY, "Failed to send WhatsApp message"),

    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");

    private final HttpStatus status;
    private final String defaultMessage;

    ErrorCode(HttpStatus status, String defaultMessage) {
        this.status = status;
        this.defaultMessage = defaultMessage;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultMessage() {
        return defaultMessage;
    }
}
