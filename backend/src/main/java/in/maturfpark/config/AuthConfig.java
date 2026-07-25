package in.maturfpark.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.client.ClientHttpRequestFactories;
import org.springframework.boot.web.client.ClientHttpRequestFactorySettings;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Wires the user-authentication module's configuration properties and the HTTP
 * client used to talk to the Meta WhatsApp Cloud API.
 */
@Configuration
@EnableConfigurationProperties({ OtpProperties.class, WhatsAppProperties.class, GoogleProperties.class })
public class AuthConfig {

	private static final Duration WHATSAPP_CONNECT_TIMEOUT = Duration.ofSeconds(5);
	
	private static final Duration WHATSAPP_READ_TIMEOUT = Duration.ofSeconds(10);

	@Bean
	public RestClient whatsAppRestClient() {
		ClientHttpRequestFactorySettings settings = ClientHttpRequestFactorySettings.DEFAULTS
				.withConnectTimeout(WHATSAPP_CONNECT_TIMEOUT).withReadTimeout(WHATSAPP_READ_TIMEOUT);
		return RestClient.builder().requestFactory(ClientHttpRequestFactories.get(settings)).build();
	}
}
