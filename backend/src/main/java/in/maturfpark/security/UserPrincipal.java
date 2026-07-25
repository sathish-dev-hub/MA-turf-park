package in.maturfpark.security;

/**
 * Lightweight authenticated customer identity stored in the security context
 * (ROLE_USER).
 */
public record UserPrincipal(Long id, String mobileNumber, String fullName) {
}
