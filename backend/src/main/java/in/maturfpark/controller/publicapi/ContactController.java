package in.maturfpark.controller.publicapi;

import in.maturfpark.dto.request.ContactInquiryRequest;
import in.maturfpark.dto.response.ContactInquiryResponse;
import in.maturfpark.service.ContactService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/contact")
@RequiredArgsConstructor
public class ContactController {

    private final ContactService contactService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContactInquiryResponse submit(@Valid @RequestBody ContactInquiryRequest request) {
        return contactService.submit(request);
    }
}
