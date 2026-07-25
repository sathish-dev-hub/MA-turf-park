package in.maturfpark.controller.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.maturfpark.domain.enums.BookingStatus;
import in.maturfpark.dto.request.UpdateBookingStatusRequest;
import in.maturfpark.dto.response.AdminBookingResponse;
import in.maturfpark.exception.GlobalExceptionHandler;
import in.maturfpark.service.BookingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("AdminBookingController")
class AdminBookingControllerTest {

    private final ObjectMapper json = new ObjectMapper();

    @Mock private BookingService bookingService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AdminBookingController(bookingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static AdminBookingResponse sampleResponse() {
        return AdminBookingResponse.builder().id(100L).bookingCode("BK-123456")
                .turfName("Football 5s Arena").status("PENDING").build();
    }

    @Test
    @DisplayName("GET /api/v1/admin/bookings returns a paged response")
    void searchReturnsPage() throws Exception {
        Page<AdminBookingResponse> page = new PageImpl<>(List.of(sampleResponse()));
        when(bookingService.search(any(), any(), any(), any(), any(), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/admin/bookings").param("page", "0").param("size", "20"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].bookingCode").value("BK-123456"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("GET /api/v1/admin/bookings/{id} returns the booking")
    void getBookingById() throws Exception {
        when(bookingService.getAdminBooking(100L)).thenReturn(sampleResponse());

        mockMvc.perform(get("/api/v1/admin/bookings/100"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(100));
    }

    @Test
    @DisplayName("PATCH /api/v1/admin/bookings/{id}/status updates the status")
    void updateStatus() throws Exception {
        when(bookingService.updateStatus(eq(100L), any(UpdateBookingStatusRequest.class)))
                .thenReturn(sampleResponse());

        mockMvc.perform(patch("/api/v1/admin/bookings/100/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                new UpdateBookingStatusRequest(BookingStatus.CONFIRMED, "approved"))))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("POST /api/v1/admin/bookings/{id}/approve confirms the booking")
    void approveBooking() throws Exception {
        when(bookingService.approve(eq(100L), any())).thenReturn(sampleResponse());

        mockMvc.perform(post("/api/v1/admin/bookings/100/approve").param("reason", "looks good"))
                .andExpect(status().isOk());
        verify(bookingService).approve(100L, "looks good");
    }

    @Test
    @DisplayName("DELETE /api/v1/admin/bookings/{id} returns 204")
    void deleteBooking() throws Exception {
        mockMvc.perform(delete("/api/v1/admin/bookings/100"))
                .andExpect(status().isNoContent());
        verify(bookingService).deleteBooking(100L);
    }
}
