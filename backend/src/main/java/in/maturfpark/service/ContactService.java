package in.maturfpark.service;

import in.maturfpark.domain.entity.ContactInquiry;
import in.maturfpark.domain.enums.InquiryStatus;
import in.maturfpark.domain.repository.ContactInquiryRepository;
import in.maturfpark.dto.request.ContactInquiryRequest;
import in.maturfpark.dto.response.ContactInquiryResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ContactService {

    private final ContactInquiryRepository contactInquiryRepository;

    @Transactional
    public ContactInquiryResponse submit(ContactInquiryRequest request) {
        ContactInquiry inquiry = ContactInquiry.builder()
                .name(request.name())
                .mobile(emptyToNull(request.mobile()))
                .email(emptyToNull(request.email()))
                .message(request.message())
                .status(InquiryStatus.NEW)
                .build();
        return toResponse(contactInquiryRepository.save(inquiry));
    }

    @Transactional(readOnly = true)
    public Page<ContactInquiryResponse> list(Pageable pageable) {
        return contactInquiryRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::toResponse);
    }

    private ContactInquiryResponse toResponse(ContactInquiry inquiry) {
        return ContactInquiryResponse.builder()
                .id(inquiry.getId())
                .name(inquiry.getName())
                .mobile(inquiry.getMobile())
                .email(inquiry.getEmail())
                .message(inquiry.getMessage())
                .status(inquiry.getStatus().name())
                .createdAt(inquiry.getCreatedAt())
                .build();
    }

    private String emptyToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }
}
