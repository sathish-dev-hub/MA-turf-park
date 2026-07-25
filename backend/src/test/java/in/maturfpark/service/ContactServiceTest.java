package in.maturfpark.service;

import in.maturfpark.domain.entity.ContactInquiry;
import in.maturfpark.domain.enums.InquiryStatus;
import in.maturfpark.domain.repository.ContactInquiryRepository;
import in.maturfpark.dto.request.ContactInquiryRequest;
import in.maturfpark.dto.response.ContactInquiryResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("ContactService")
class ContactServiceTest {

    @Mock private ContactInquiryRepository contactInquiryRepository;

    @InjectMocks
    private ContactService contactService;

    @Test
    @DisplayName("submit persists a NEW inquiry and returns it mapped")
    void submitPersistsInquiry() {
        when(contactInquiryRepository.save(any(ContactInquiry.class))).thenAnswer(inv -> {
            ContactInquiry c = inv.getArgument(0);
            c.setId(1L);
            return c;
        });

        ContactInquiryResponse response = contactService.submit(new ContactInquiryRequest(
                "Jane Player", "9876543210", "jane@example.com", "Do you offer memberships?"));

        assertThat(response.name()).isEqualTo("Jane Player");
        assertThat(response.status()).isEqualTo(InquiryStatus.NEW.name());
    }

    @Test
    @DisplayName("submit converts blank optional fields to null")
    void submitBlankOptionalsBecomeNull() {
        ArgumentCaptor<ContactInquiry> captor = ArgumentCaptor.forClass(ContactInquiry.class);
        when(contactInquiryRepository.save(any(ContactInquiry.class))).thenAnswer(inv -> inv.getArgument(0));

        contactService.submit(new ContactInquiryRequest("Jane", "  ", "", "Message body"));

        verify(contactInquiryRepository).save(captor.capture());
        assertThat(captor.getValue().getMobile()).isNull();
        assertThat(captor.getValue().getEmail()).isNull();
    }

    @Test
    @DisplayName("list returns a mapped, newest-first page")
    void listReturnsMappedPage() {
        ContactInquiry inquiry = ContactInquiry.builder()
                .id(1L).name("Jane").message("Hi").status(InquiryStatus.NEW).build();
        Page<ContactInquiry> page = new PageImpl<>(List.of(inquiry));
        when(contactInquiryRepository.findAllByOrderByCreatedAtDesc(any(PageRequest.class))).thenReturn(page);

        Page<ContactInquiryResponse> result = contactService.list(PageRequest.of(0, 20));

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).name()).isEqualTo("Jane");
    }
}
