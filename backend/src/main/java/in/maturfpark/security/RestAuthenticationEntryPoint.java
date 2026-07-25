package in.maturfpark.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.exception.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Emits the same {@code ProblemDetail} JSON shape as
 * {@link in.maturfpark.exception.GlobalExceptionHandler} for unauthenticated
 * requests rejected by the security filter chain (before DispatcherServlet, so
 * {@code @RestControllerAdvice} never sees these).
 */
@Component
@RequiredArgsConstructor
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

	private final ObjectMapper objectMapper;

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		var pd = ProblemDetailFactory.build(ErrorCode.UNAUTHORIZED.status(), ErrorCode.UNAUTHORIZED.name(),
				ErrorCode.UNAUTHORIZED.defaultMessage());
		response.setStatus(pd.getStatus());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getWriter(), pd);
	}
}
