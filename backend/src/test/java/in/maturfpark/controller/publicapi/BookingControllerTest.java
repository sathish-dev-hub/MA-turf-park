package in.maturfpark.controller.publicapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import in.maturfpark.domain.enums.BookingSource;
import in.maturfpark.dto.request.CreateBookingRequest;
import in.maturfpark.dto.response.BookingResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.exception.GlobalExceptionHandler;
import in.maturfpark.service.BookingService;
import in.maturfpark.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("BookingController")
class BookingControllerTest {

    private final ObjectMapper json = new ObjectMapper()
            .findAndRegisterModules()
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @Mock private BookingService bookingService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BookingController(bookingService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/bookings creates a booking and returns 201")
    void createsBooking() throws Exception {
        when(bookingService.createBooking(any(CreateBookingRequest.class), eq(BookingSource.WEB)))
                .thenReturn(BookingResponse.builder().id("BK-123456").status("Pending")
                        .turfId("football-5s").build());

        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(TestFixtures.createBookingRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value("BK-123456"))
                .andExpect(jsonPath("$.status").value("Pending"));
    }

    @Test
    @DisplayName("POST /api/v1/bookings rejects an invalid body with 400")
    void rejectsInvalidBody() throws Exception {
        CreateBookingRequest invalid = new CreateBookingRequest(
                "", LocalDate.now().plusDays(1), 5, 1, "ab", "123"); // blank turf, short name, bad mobile

        mockMvc.perform(post("/api/v1/bookings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("GET /api/v1/bookings/{code} returns the booking")
    void getsBookingByCode() throws Exception {
        when(bookingService.getByCode("BK-123456"))
                .thenReturn(BookingResponse.builder().id("BK-123456").status("Confirmed").build());

        mockMvc.perform(get("/api/v1/bookings/BK-123456"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("Confirmed"));
    }

    @Test
    @DisplayName("GET /api/v1/bookings/{code} returns 404 for an unknown code")
    void getMissingBookingReturns404() throws Exception {
        when(bookingService.getByCode("NOPE"))
                .thenThrow(new ApiException(ErrorCode.BOOKING_NOT_FOUND, "not found"));

        mockMvc.perform(get("/api/v1/bookings/NOPE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOOKING_NOT_FOUND"));
    }
}
