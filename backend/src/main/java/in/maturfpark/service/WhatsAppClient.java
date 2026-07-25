package in.maturfpark.service;

import in.maturfpark.config.WhatsAppProperties;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

/**
 * Sends OTP messages over the Meta WhatsApp Cloud API.
 *
 * <p>
 * When {@code app.whatsapp.enabled=false} (default in dev) the code is logged
 * instead of dispatched, so the full auth flow is testable without live Meta
 * credentials. In prod, a pre-approved WhatsApp <b>template</b> is used because
 * Meta only allows business-initiated messages via templates.
 * </p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WhatsAppClient {

	private final WhatsAppProperties properties;
	private final RestClient whatsAppRestClient;

	public void sendOtp(String mobileNumber, String code, OtpPurpose purpose) {
		if (!properties.enabled()) {
			log.warn("[WhatsApp DISABLED] OTP for {} [{}] = {} (enable app.whatsapp.enabled to dispatch)", mobileNumber,
					purpose, code);
			return;
		}

		String recipient = toInternational(mobileNumber);
		Map<String, Object> payload = buildTemplatePayload(recipient, code);

		try {
			whatsAppRestClient.post().uri(properties.messagesUrl())
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.accessToken())
					.contentType(MediaType.APPLICATION_JSON).body(payload).retrieve().toBodilessEntity();
			log.info("WhatsApp OTP dispatched to {} [{}]", mobileNumber, purpose);
		} catch (RestClientException ex) {
			log.error("WhatsApp OTP dispatch failed for {} [{}]: {}", mobileNumber, purpose, ex.getMessage());
			throw new ApiException(ErrorCode.WHATSAPP_SEND_FAILED,
					"Could not send the verification code. Please try again shortly.");
		}
	}

	/**
	 * Sends a free-text announcement (event publish broadcast). When WhatsApp is
	 * disabled the message is logged instead of dispatched, mirroring the OTP
	 * flow so broadcasts are fully testable without live credentials.
	 */
	public void sendAnnouncement(String mobileNumber, String message) {
		if (!properties.enabled()) {
			log.warn("[WhatsApp DISABLED] Announcement to {} = {}", mobileNumber, message);
			return;
		}
		String recipient = toInternational(mobileNumber);
		Map<String, Object> payload = Map.of("messaging_product", "whatsapp", "to", recipient, "type", "text", "text",
				Map.of("body", message));
		try {
			whatsAppRestClient.post().uri(properties.messagesUrl())
					.header(HttpHeaders.AUTHORIZATION, "Bearer " + properties.accessToken())
					.contentType(MediaType.APPLICATION_JSON).body(payload).retrieve().toBodilessEntity();
		} catch (RestClientException ex) {
			log.error("WhatsApp announcement failed for {}: {}", mobileNumber, ex.getMessage());
		}
	}

	private String toInternational(String mobileNumber) {
		if (mobileNumber != null && mobileNumber.length() == 10) {
			return properties.defaultCountryCode() + mobileNumber;
		}
		return mobileNumber;
	}

	/**
	 * Builds a template message whose body has a single {{1}} placeholder for the
	 * code. Adjust the template name/language via {@code app.whatsapp.*} to match
	 * your approved template.
	 */
	private Map<String, Object> buildTemplatePayload(String recipient, String code) {
		Map<String, Object> bodyParam = Map.of("type", "text", "text", code);
		Map<String, Object> bodyComponent = Map.of("type", "body", "parameters", List.of(bodyParam));
		Map<String, Object> template = Map.of("name", properties.templateName(), "language",
				Map.of("code", properties.templateLanguage()), "components", List.of(bodyComponent));
		return Map.of("messaging_product", "whatsapp", "to", recipient, "type", "template", "template", template);
	}
}
