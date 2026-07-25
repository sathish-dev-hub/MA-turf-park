package in.maturfpark.integration;

import in.maturfpark.security.JwtTokenProvider;
import in.maturfpark.support.AbstractIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Security (end-to-end filter chain)")
class SecurityIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    private String adminToken() {
        return jwtTokenProvider.generateToken(1L, "9999999999", "SUPER_ADMIN");
    }

    private String userToken() {
        return jwtTokenProvider.generateUserToken(1L, "9876543210", "Test Player");
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(url(path), HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    @Test
    @DisplayName("public GET endpoints are reachable without a token")
    void publicEndpointsAreOpen() {
        assertThat(get("/api/v1/turfs", null).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("admin endpoint without a token returns 401 with a ProblemDetail body")
    void adminWithoutTokenIsUnauthorized() {
        ResponseEntity<String> response = get("/api/v1/admin/bookings", null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).contains("UNAUTHORIZED");
    }

    @Test
    @DisplayName("admin endpoint with a customer (USER) token returns 403")
    void adminWithUserTokenIsForbidden() {
        ResponseEntity<String> response = get("/api/v1/admin/bookings", userToken());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(response.getBody()).contains("FORBIDDEN");
    }

    @Test
    @DisplayName("admin endpoint with a valid ADMIN token returns 200")
    void adminWithAdminTokenSucceeds() {
        assertThat(get("/api/v1/admin/bookings", adminToken()).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("a garbage/invalid token is rejected with 401")
    void invalidTokenIsUnauthorized() {
        assertThat(get("/api/v1/admin/bookings", "not-a-real-jwt").getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("user endpoint requires authentication (401 without token, 200 with USER token)")
    void userEndpointRequiresAuth() {
        assertThat(get("/api/v1/user/bookings", null).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(get("/api/v1/user/bookings", userToken()).getStatusCode()).isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("pagination params beyond the allowed maximum return 400 (@Max bound)")
    void paginationBoundEnforced() {
        ResponseEntity<String> response = get("/api/v1/admin/bookings?size=1000", adminToken());

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).contains("VALIDATION_ERROR");
    }
}
