package in.maturfpark.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

	private static final Logger log = LoggerFactory.getLogger(JwtAuthFilter.class);
	private static final String BEARER_PREFIX = "Bearer ";

	private final JwtTokenProvider tokenProvider;

	@Override
	protected void doFilterInternal(@NonNull HttpServletRequest request, @NonNull HttpServletResponse response,
			@NonNull FilterChain filterChain) throws ServletException, IOException {

		String token = resolveToken(request);
		if (StringUtils.hasText(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
			try {
				Claims claims = tokenProvider.parse(token);
				Long id = Long.valueOf(claims.getSubject());
				String type = claims.get("type", String.class);

				UsernamePasswordAuthenticationToken authentication = JwtTokenProvider.TYPE_USER.equals(type)
						? buildUserAuthentication(id, claims)
						: buildAdminAuthentication(id, claims);

				authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
				SecurityContextHolder.getContext().setAuthentication(authentication);
			} catch (ExpiredJwtException ex) {
				log.debug("Rejected expired JWT for request {}", request.getRequestURI());
				SecurityContextHolder.clearContext();
			} catch (JwtException | IllegalArgumentException ex) {
				log.warn("Rejected invalid JWT for request {}: {}", request.getRequestURI(), ex.getMessage());
				SecurityContextHolder.clearContext();
			}
		}
		filterChain.doFilter(request, response);
	}

	private UsernamePasswordAuthenticationToken buildAdminAuthentication(Long id, Claims claims) {
		String username = claims.get("username", String.class);
		String role = claims.get("role", String.class);
		AdminPrincipal principal = new AdminPrincipal(id, username, role);
		List<SimpleGrantedAuthority> authorities = List.of(new SimpleGrantedAuthority("ROLE_ADMIN"),
				new SimpleGrantedAuthority("ROLE_" + role));
		return new UsernamePasswordAuthenticationToken(principal, null, authorities);
	}

	private UsernamePasswordAuthenticationToken buildUserAuthentication(Long id, Claims claims) {
		String mobile = claims.get("mobile", String.class);
		String fullName = claims.get("fullName", String.class);
		UserPrincipal principal = new UserPrincipal(id, mobile, fullName);
		return new UsernamePasswordAuthenticationToken(principal, null,
				List.of(new SimpleGrantedAuthority("ROLE_USER")));
	}

	private String resolveToken(HttpServletRequest request) {
		String header = request.getHeader("Authorization");
		if (StringUtils.hasText(header) && header.startsWith(BEARER_PREFIX)) {
			return header.substring(BEARER_PREFIX.length());
		}
		return null;
	}
}
