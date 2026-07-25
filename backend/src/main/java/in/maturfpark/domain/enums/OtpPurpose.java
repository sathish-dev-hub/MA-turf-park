package in.maturfpark.domain.enums;

/** Reason an OTP was issued; scopes verification so a reset code cannot be reused for registration. */
public enum OtpPurpose {
    REGISTRATION,
    PASSWORD_RESET,
    MOBILE_CHANGE
}
