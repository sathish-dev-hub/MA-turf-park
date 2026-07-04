package in.maturfpark.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtil {

    private SecurityUtil() {
    }

    /** Returns the current authenticated admin, or null for public/unauthenticated calls. */
    public static AdminPrincipal currentAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AdminPrincipal principal) {
            return principal;
        }
        return null;
    }

    public static Long currentAdminId() {
        AdminPrincipal admin = currentAdmin();
        return admin != null ? admin.id() : null;
    }

    /** Returns the current authenticated customer, or null for admin/unauthenticated calls. */
    public static UserPrincipal currentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UserPrincipal principal) {
            return principal;
        }
        return null;
    }

    public static Long currentUserId() {
        UserPrincipal user = currentUser();
        return user != null ? user.id() : null;
    }
}
