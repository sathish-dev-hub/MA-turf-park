package in.maturfpark.security;

import in.maturfpark.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.util.Base64;
import java.util.Date;
import java.util.Map;

@Component
public class JwtTokenProvider {

	/** Distinguishes admin tokens from customer tokens (see {@code type} claim). */
	public static final String TYPE_ADMIN = "ADMIN";
	public static final String TYPE_USER = "USER";

	private final JwtProperties properties;
	private final SecretKey key;

	public JwtTokenProvider(JwtProperties properties) {
		this.properties = properties;
		this.key = Keys.hmacShaKeyFor(Base64.getDecoder().decode(properties.secret()));
	}

	public String generateToken(Long adminId, String username, String role) {
		return buildToken(adminId, TYPE_ADMIN, Map.of("username", username, "role", role));
	}

	public String generateUserToken(Long userId, String mobileNumber, String fullName) {
		return buildToken(userId, TYPE_USER, Map.of("mobile", mobileNumber, "fullName", fullName));
	}

	private String buildToken(Long subjectId, String type, Map<String, Object> extraClaims) {
		Date now = new Date();
		Date expiry = new Date(now.getTime() + properties.expirationSeconds() * 1000);
		return Jwts.builder().subject(String.valueOf(subjectId)).issuer(properties.issuer()).claim("type", type)
				.claims(extraClaims).issuedAt(now).expiration(expiry).signWith(key, Jwts.SIG.HS256).compact();
	}

	public Claims parse(String token) {
		return Jwts.parser().verifyWith(key).requireIssuer(properties.issuer()).build().parseSignedClaims(token)
				.getPayload();
	}

	public long expirationSeconds() {
		return properties.expirationSeconds();
	}
}
