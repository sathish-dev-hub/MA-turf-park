package in.maturfpark.exception;

import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.stream.Collectors;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

	@ExceptionHandler(ApiException.class)
	public ProblemDetail handleApi(ApiException ex) {
		ErrorCode code = ex.getErrorCode();
		return ProblemDetailFactory.build(code.status(), code.name(), ex.getMessage());
	}

	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ProblemDetail handleValidation(MethodArgumentNotValidException ex) {
		String detail = ex.getBindingResult().getFieldErrors().stream().map(this::formatFieldError)
				.collect(Collectors.joining("; "));
		return ProblemDetailFactory.build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR.name(),
				detail.isBlank() ? "Validation failed" : detail);
	}

	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ProblemDetail handleMalformedBody(HttpMessageNotReadableException ex) {
		return ProblemDetailFactory.build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR.name(),
				"Malformed request body");
	}

	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ProblemDetail handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		return ProblemDetailFactory.build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR.name(),
				"Invalid value for parameter '" + ex.getName() + "'");
	}

	@ExceptionHandler(ConstraintViolationException.class)
	public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
		String detail = ex.getConstraintViolations().stream().map(v -> v.getPropertyPath() + ": " + v.getMessage())
				.collect(Collectors.joining("; "));
		return ProblemDetailFactory.build(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR.name(), detail);
	}

	@ExceptionHandler(DataIntegrityViolationException.class)
	public ProblemDetail handleDataIntegrityViolation(DataIntegrityViolationException ex) {
		log.warn("Data integrity violation: {}", ex.getMessage());
		return ProblemDetailFactory.build(HttpStatus.CONFLICT, "DATA_CONFLICT",
				"The request conflicts with existing data");
	}

	@ExceptionHandler(ObjectOptimisticLockingFailureException.class)
	public ProblemDetail handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
		return ProblemDetailFactory.build(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
				"This record was updated by someone else. Please refresh and try again.");
	}

	@ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
	public ProblemDetail handleUploadTooLarge(org.springframework.web.multipart.MaxUploadSizeExceededException ex) {
		return ProblemDetailFactory.build(HttpStatus.PAYLOAD_TOO_LARGE, ErrorCode.MEDIA_TOO_LARGE.name(),
				"Image is too large. Please upload a smaller file.");
	}

	@ExceptionHandler(AccessDeniedException.class)
	public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
		return ProblemDetailFactory.build(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN.name(),
				ErrorCode.FORBIDDEN.defaultMessage());
	}

	@ExceptionHandler(Exception.class)
	public ProblemDetail handleGeneric(Exception ex) {
		log.error("Unhandled exception", ex);
		return ProblemDetailFactory.build(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.INTERNAL_ERROR.name(),
				ErrorCode.INTERNAL_ERROR.defaultMessage());
	}

	private String formatFieldError(FieldError fieldError) {
		return fieldError.getField() + ": " + fieldError.getDefaultMessage();
	}
}
