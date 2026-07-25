package in.maturfpark.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import in.maturfpark.domain.entity.AdminUser;
import in.maturfpark.domain.entity.Turf;
import in.maturfpark.domain.enums.AdminRole;
import in.maturfpark.domain.repository.AdminUserRepository;
import in.maturfpark.domain.repository.TurfRepository;
import in.maturfpark.dto.request.AdminLoginRequest;
import in.maturfpark.dto.request.CreateBookingRequest;
import in.maturfpark.security.JwtTokenProvider;
import in.maturfpark.support.AbstractIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Booking flow (end-to-end)")
class BookingFlowIntegrationTest extends AbstractIntegrationTest {

    @Autowired private TurfRepository turfRepository;
    @Autowired private AdminUserRepository adminUserRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtTokenProvider jwtTokenProvider;
    @Autowired private ObjectMapper objectMapper;

    private String turfSlug;

    @BeforeEach
    void seedTurf() {
        turfSlug = "it-turf-" + System.nanoTime();
        turfRepository.save(Turf.builder()
                .slug(turfSlug).name("IT Arena").sport("Football")
                .highlights(List.of("lights")).rating(new BigDecimal("4.5")).reviewCount(1)
                .sortOrder(0).active(true).createdAt(OffsetDateTime.now()).updatedAt(OffsetDateTime.now())
                .build());
    }

    private ResponseEntity<String> postJson(String path, Object body, String token) throws Exception {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(url(path), HttpMethod.POST,
                new HttpEntity<>(objectMapper.writeValueAsString(body), headers), String.class);
    }

    private ResponseEntity<String> get(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        if (token != null) {
            headers.setBearerAuth(token);
        }
        return rest.exchange(url(path), HttpMethod.GET, new HttpEntity<>(headers), String.class);
    }

    @Test
    @DisplayName("customer books a slot, re-booking it is blocked, and an admin approves it")
    void endToEndBookingLifecycle() throws Exception {
        CreateBookingRequest request = new CreateBookingRequest(
                turfSlug, LocalDate.now().plusDays(1), 5, 1, "Integration Player", "9876543210");

        // 1) Public booking creation
        ResponseEntity<String> created = postJson("/api/v1/bookings", request, null);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        JsonNode createdBody = objectMapper.readTree(created.getBody());
        String bookingCode = createdBody.get("id").asText();
        assertThat(bookingCode).matches("^BK-\\d{6}$");

        // 2) Booking is retrievable by code
        assertThat(get("/api/v1/bookings/" + bookingCode, null).getStatusCode()).isEqualTo(HttpStatus.OK);

        // 3) Re-booking the same slot is rejected (double-booking prevention)
        ResponseEntity<String> duplicate = postJson("/api/v1/bookings", request, null);
        assertThat(duplicate.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
        assertThat(duplicate.getBody()).contains("SLOT_UNAVAILABLE");

        // 4) Admin lists the booking and approves it
        String adminToken = jwtTokenProvider.generateToken(1L, "9999999999", "SUPER_ADMIN");
        ResponseEntity<String> list = get("/api/v1/admin/bookings?turfId=" + turfSlug, adminToken);
        assertThat(list.getStatusCode()).isEqualTo(HttpStatus.OK);
        long bookingId = objectMapper.readTree(list.getBody()).get("content").get(0).get("id").asLong();

        ResponseEntity<String> approved = postJson(
                "/api/v1/admin/bookings/" + bookingId + "/approve?reason=verified", null, adminToken);
        assertThat(approved.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(objectMapper.readTree(approved.getBody()).get("status").asText()).isEqualTo("CONFIRMED");
    }

    @Test
    @DisplayName("admin login returns a token for valid credentials and 401 for a wrong password")
    void adminLoginEndToEnd() throws Exception {
        String username = "admin-" + System.nanoTime();
        adminUserRepository.save(AdminUser.builder()
                .username(username).passwordHash(passwordEncoder.encode("Admin@123"))
                .fullName("IT Admin").role(AdminRole.SUPER_ADMIN).active(true).build());

        ResponseEntity<String> ok = postJson("/api/v1/admin/auth/login",
                new AdminLoginRequest(username, "Admin@123"), null);
        assertThat(ok.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(objectMapper.readTree(ok.getBody()).get("accessToken").asText()).isNotBlank();

        ResponseEntity<String> bad = postJson("/api/v1/admin/auth/login",
                new AdminLoginRequest(username, "WrongPass@1"), null);
        assertThat(bad.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("booking a past date is rejected with 400")
    void rejectsPastDateBooking() throws Exception {
        CreateBookingRequest pastDate = new CreateBookingRequest(
                turfSlug, LocalDate.now().minusDays(1), 5, 1, "Integration Player", "9876543210");

        ResponseEntity<String> response = postJson("/api/v1/bookings", pastDate, null);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    }
}
