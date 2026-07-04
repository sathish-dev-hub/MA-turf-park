package in.maturfpark.security;

/** Lightweight authenticated admin identity stored in the security context. */
public record AdminPrincipal(Long id, String username, String role) {
}
