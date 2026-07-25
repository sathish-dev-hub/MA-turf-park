package in.maturfpark.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Meta WhatsApp Cloud API settings (bound from {@code app.whatsapp.*}). When
 * {@code enabled=false} (default in dev), OtpService logs the code instead of
 * calling Meta, so the flow is fully testable without live credentials.
 */
@ConfigurationProperties(prefix = "app.whatsapp")
public record WhatsAppProperties(boolean enabled, String apiBaseUrl, String apiVersion, String phoneNumberId,
		String accessToken, String templateName, String templateLanguage, String defaultCountryCode) {
	public WhatsAppProperties {
		if (apiBaseUrl == null || apiBaseUrl.isBlank())
			apiBaseUrl = "https://graph.facebook.com";
		if (apiVersion == null || apiVersion.isBlank())
			apiVersion = "v21.0";
		if (templateName == null || templateName.isBlank())
			templateName = "otp_verification";
		if (templateLanguage == null || templateLanguage.isBlank())
			templateLanguage = "en_US";
		if (defaultCountryCode == null || defaultCountryCode.isBlank())
			defaultCountryCode = "91";
		if (enabled && (phoneNumberId == null || phoneNumberId.isBlank())) {
			throw new IllegalStateException("app.whatsapp.phone-number-id must be set when app.whatsapp.enabled=true");
		}
		if (enabled && (accessToken == null || accessToken.isBlank())) {
			throw new IllegalStateException("app.whatsapp.access-token must be set when app.whatsapp.enabled=true");
		}
	}

	/**
	 * Full messages endpoint, e.g.
	 * https://graph.facebook.com/v21.0/{phoneNumberId}/messages
	 */
	public String messagesUrl() {
		return apiBaseUrl + "/" + apiVersion + "/" + phoneNumberId + "/messages";
	}
}
