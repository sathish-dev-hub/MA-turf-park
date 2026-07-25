package in.maturfpark.security;

import in.maturfpark.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("JwtTokenProvider")
class JwtTokenProviderTest {

    private static final String ISSUER = "maturfpark";

    private JwtTokenProvider provider;

    /** Deterministically build a valid Base64-encoded 32-byte HS256 key from a seed. */
    private static String key(String seed) {
        byte[] raw = Arrays.copyOf(seed.getBytes(StandardCharsets.UTF_8), 32);
        return Base64.getEncoder().encodeToString(raw);
    }

    private JwtTokenProvider providerWith(String secret, long expirySeconds, String issuer) {
        return new JwtTokenProvider(new JwtProperties(secret, expirySeconds, issuer));
    }

    @BeforeEach
    void setUp() {
        provider = providerWith(key("primary-signing-key"), 3600, ISSUER);
    }

    @Test
    @DisplayName("admin token round-trips with type, subject and role claims")
    void adminTokenRoundTrips() {
        String token = provider.generateToken(42L, "9876543210", "SUPER_ADMIN");

        Claims claims = provider.parse(token);

        assertThat(claims.getSubject()).isEqualTo("42");
        assertThat(claims.get("type", String.class)).isEqualTo(JwtTokenProvider.TYPE_ADMIN);
        assertThat(claims.get("username", String.class)).isEqualTo("9876543210");
        assertThat(claims.get("role", String.class)).isEqualTo("SUPER_ADMIN");
        assertThat(claims.getIssuer()).isEqualTo(ISSUER);
    }

    @Test
    @DisplayName("user token round-trips with type USER and customer claims")
    void userTokenRoundTrips() {
        String token = provider.generateUserToken(7L, "9876543210", "Test Player");

        Claims claims = provider.parse(token);

        assertThat(claims.getSubject()).isEqualTo("7");
        assertThat(claims.get("type", String.class)).isEqualTo(JwtTokenProvider.TYPE_USER);
        assertThat(claims.get("mobile", String.class)).isEqualTo("9876543210");
        assertThat(claims.get("fullName", String.class)).isEqualTo("Test Player");
    }

    @Test
    @DisplayName("parsing an expired token throws ExpiredJwtException")
    void rejectsExpiredToken() {
        // Negative expiry -> token's exp is in the past the moment it's minted.
        JwtTokenProvider expiredProvider = providerWith(key("primary-signing-key"), -3600, ISSUER);
        String token = expiredProvider.generateToken(1L, "9876543210", "OPERATOR");

        assertThatThrownBy(() -> provider.parse(token))
                .isInstanceOf(ExpiredJwtException.class);
    }

    @Test
    @DisplayName("parsing a token signed with a different key throws JwtException")
    void rejectsTamperedSignature() {
        JwtTokenProvider attacker = providerWith(key("some-other-key"), 3600, ISSUER);
        String forged = attacker.generateToken(1L, "9876543210", "SUPER_ADMIN");

        assertThatThrownBy(() -> provider.parse(forged))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("parsing a token with a mismatched issuer is rejected")
    void rejectsWrongIssuer() {
        JwtTokenProvider foreignIssuer = providerWith(key("primary-signing-key"), 3600, "someone-else");
        String token = foreignIssuer.generateToken(1L, "9876543210", "SUPER_ADMIN");

        assertThatThrownBy(() -> provider.parse(token))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("parsing structurally invalid input throws")
    void rejectsGarbageToken() {
        assertThatThrownBy(() -> provider.parse("not-a-jwt"))
                .isInstanceOf(RuntimeException.class);
    }

    @Test
    @DisplayName("expirationSeconds exposes the configured TTL")
    void exposesConfiguredTtl() {
        assertThat(provider.expirationSeconds()).isEqualTo(3600);
    }
}
