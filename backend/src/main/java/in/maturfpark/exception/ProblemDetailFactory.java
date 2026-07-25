package in.maturfpark.exception;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import java.net.URI;
import java.time.OffsetDateTime;

public final class ProblemDetailFactory {

	private static final String TYPE_BASE = "https://api.maturfpark.in/errors/";

	private ProblemDetailFactory() {
	}

	public static ProblemDetail build(HttpStatus status, String code, String detail) {
		ProblemDetail pd = ProblemDetail.forStatusAndDetail(status, detail);
		pd.setTitle(code);
		pd.setType(URI.create(TYPE_BASE + code.toLowerCase().replace('_', '-')));
		pd.setProperty("code", code);
		pd.setProperty("timestamp", OffsetDateTime.now().toString());
		return pd;
	}
}
