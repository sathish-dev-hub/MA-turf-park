package in.maturfpark.controller.publicapi;

import in.maturfpark.dto.response.AvailabilityResponse;
import in.maturfpark.dto.response.TurfResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.exception.GlobalExceptionHandler;
import in.maturfpark.service.AvailabilityService;
import in.maturfpark.service.TurfService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
@DisplayName("TurfController")
class TurfControllerTest {

    @Mock private TurfService turfService;
    @Mock private AvailabilityService availabilityService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new TurfController(turfService, availabilityService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("GET /api/v1/turfs lists active turfs")
    void listsTurfs() throws Exception {
        when(turfService.listActive()).thenReturn(List.of(
                TurfResponse.builder().id("football-5s").slug("football-5s").name("Football 5s Arena").build()));

        mockMvc.perform(get("/api/v1/turfs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slug").value("football-5s"));
    }

    @Test
    @DisplayName("GET /api/v1/turfs/{slug} returns a single turf")
    void getsTurfBySlug() throws Exception {
        when(turfService.getBySlug("football-5s")).thenReturn(
                TurfResponse.builder().slug("football-5s").name("Football 5s Arena").build());

        mockMvc.perform(get("/api/v1/turfs/football-5s"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Football 5s Arena"));
    }

    @Test
    @DisplayName("GET /api/v1/turfs/{slug} returns 404 for an unknown slug")
    void unknownSlugReturns404() throws Exception {
        when(turfService.getBySlug("ghost"))
                .thenThrow(new ApiException(ErrorCode.TURF_NOT_FOUND, "Turf not found"));

        mockMvc.perform(get("/api/v1/turfs/ghost"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TURF_NOT_FOUND"));
    }

    @Test
    @DisplayName("GET /api/v1/turfs/{slug}/availability returns availability (defaults date to today)")
    void getsAvailability() throws Exception {
        when(availabilityService.getAvailability(eq("football-5s"), any(LocalDate.class))).thenReturn(
                AvailabilityResponse.builder().turfId("football-5s").date(LocalDate.now())
                        .bookedSlots(List.of()).availableStarts(Map.of(1, List.of("06:00 AM")))
                        .pricePerHour(new BigDecimal("800.00")).weekend(false).build());

        mockMvc.perform(get("/api/v1/turfs/football-5s/availability"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.turfId").value("football-5s"))
                .andExpect(jsonPath("$.pricePerHour").value(800.00));
    }
}
