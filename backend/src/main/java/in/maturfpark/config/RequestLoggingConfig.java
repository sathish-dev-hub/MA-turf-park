package in.maturfpark.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.web.filter.CommonsRequestLoggingFilter;

/**
 * Logs every incoming HTTP request (method, URI, query string, client info and
 * payload) in the dev profile only. View output at DEBUG level for
 * {@code org.springframework.web.filter.CommonsRequestLoggingFilter}.
 */
@Configuration
@Profile("dev")
public class RequestLoggingConfig {

    @Bean
    public CommonsRequestLoggingFilter requestLoggingFilter() {
        CommonsRequestLoggingFilter filter = new CommonsRequestLoggingFilter();
        filter.setIncludeClientInfo(true);
        filter.setIncludeQueryString(true);
        filter.setIncludePayload(true);
        filter.setMaxPayloadLength(10_000);
        filter.setIncludeHeaders(false);
        filter.setAfterMessagePrefix("HTTP REQUEST: ");
        return filter;
    }
}
