package in.maturfpark.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Wires the user-authentication module's configuration properties and the
 * HTTP client used to talk to the Meta WhatsApp Cloud API.
 */
@Configuration
@EnableConfigurationProperties({OtpProperties.class, WhatsAppProperties.class})
public class AuthConfig {

    @Bean
    public RestClient whatsAppRestClient() {
        return RestClient.create();
    }
}
