package in.maturfpark.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.exception.ProblemDetailFactory;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/**
 * Emits the same {@code ProblemDetail} JSON shape as
 * {@link in.maturfpark.exception.GlobalExceptionHandler} for
 * authenticated-but-unauthorized requests rejected by the security filter chain
 * (before DispatcherServlet, so {@code @RestControllerAdvice} never sees
 * these).
 */
@Component
@RequiredArgsConstructor
public class RestAccessDeniedHandler implements AccessDeniedHandler {

	private final ObjectMapper objectMapper;

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		var pd = ProblemDetailFactory.build(ErrorCode.FORBIDDEN.status(), ErrorCode.FORBIDDEN.name(),
				ErrorCode.FORBIDDEN.defaultMessage());
		response.setStatus(pd.getStatus());
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		objectMapper.writeValue(response.getWriter(), pd);
	}
}
