package in.maturfpark.exception;

import lombok.Getter;

@Getter
public class ApiException extends RuntimeException {

	/**
	 * 
	 */
	private static final long serialVersionUID = -1145175761820686480L;
	
	private final ErrorCode errorCode;

	public ApiException(ErrorCode errorCode) {
		super(errorCode.defaultMessage());
		this.errorCode = errorCode;
	}

	public ApiException(ErrorCode errorCode, String message) {
		super(message);
		this.errorCode = errorCode;
	}
}
