package in.maturfpark.controller.admin;

import in.maturfpark.dto.response.ContactInquiryResponse;
import in.maturfpark.dto.response.PagedResponse;
import in.maturfpark.service.ContactService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/contact-inquiries")
@RequiredArgsConstructor
@Validated
public class AdminContactController {

	private final ContactService contactService;

	@GetMapping
	public PagedResponse<ContactInquiryResponse> list(@RequestParam(defaultValue = "0") @Min(0) int page,
			@RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
		return PagedResponse.from(contactService.list(PageRequest.of(page, size)));
	}
}
