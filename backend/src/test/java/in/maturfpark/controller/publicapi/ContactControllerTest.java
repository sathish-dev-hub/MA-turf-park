package in.maturfpark.controller.publicapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.maturfpark.dto.request.ContactInquiryRequest;
import in.maturfpark.dto.response.ContactInquiryResponse;
import in.maturfpark.exception.GlobalExceptionHandler;
import in.maturfpark.service.ContactService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("ContactController")
class ContactControllerTest {

    private final ObjectMapper json = new ObjectMapper();

    @Mock private ContactService contactService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ContactController(contactService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/contact accepts a valid inquiry and returns 201")
    void submitsInquiry() throws Exception {
        when(contactService.submit(any(ContactInquiryRequest.class)))
                .thenReturn(ContactInquiryResponse.builder().id(1L).name("Jane").status("NEW").build());

        mockMvc.perform(post("/api/v1/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new ContactInquiryRequest(
                                "Jane Player", "9876543210", "jane@example.com", "Do you offer memberships?"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("NEW"));
    }

    @Test
    @DisplayName("POST /api/v1/contact rejects a blank message with 400")
    void rejectsBlankMessage() throws Exception {
        mockMvc.perform(post("/api/v1/contact")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(new ContactInquiryRequest(
                                "Jane Player", "9876543210", "jane@example.com", ""))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
