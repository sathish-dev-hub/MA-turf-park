package in.maturfpark.exception;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Exercises every {@link GlobalExceptionHandler} branch through a standalone
 * MockMvc wired to a tiny probe controller that raises each exception type.
 * Standalone setup keeps this deterministic and free of Spring/security context.
 */
@DisplayName("GlobalExceptionHandler")
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ProbeController())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("ApiException maps to its ErrorCode status and code")
    void mapsApiException() throws Exception {
        mockMvc.perform(get("/probe/api-exception"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("BOOKING_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("Booking gone"));
    }

    @Test
    @DisplayName("@Valid body failure maps to 400 VALIDATION_ERROR with field detail")
    void mapsBeanValidation() throws Exception {
        mockMvc.perform(post("/probe/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("name")));
    }

    @Test
    @DisplayName("malformed JSON body maps to 400 VALIDATION_ERROR")
    void mapsMalformedBody() throws Exception {
        mockMvc.perform(post("/probe/validate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ not valid json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.detail").value("Malformed request body"));
    }

    @Test
    @DisplayName("path variable type mismatch maps to 400 VALIDATION_ERROR")
    void mapsTypeMismatch() throws Exception {
        mockMvc.perform(get("/probe/typed/not-a-number"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("DataIntegrityViolationException maps to 409 DATA_CONFLICT")
    void mapsDataIntegrity() throws Exception {
        mockMvc.perform(get("/probe/data-integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DATA_CONFLICT"));
    }

    @Test
    @DisplayName("ObjectOptimisticLockingFailureException maps to 409 CONCURRENT_UPDATE")
    void mapsOptimisticLock() throws Exception {
        mockMvc.perform(get("/probe/optimistic"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("CONCURRENT_UPDATE"));
    }

    @Test
    @DisplayName("AccessDeniedException maps to 403 FORBIDDEN")
    void mapsAccessDenied() throws Exception {
        mockMvc.perform(get("/probe/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
    }

    @Test
    @DisplayName("an unexpected exception maps to 500 INTERNAL_ERROR without leaking details")
    void mapsGeneric() throws Exception {
        mockMvc.perform(get("/probe/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("Unexpected error"));
    }

    @RestController
    static class ProbeController {

        record ProbeBody(@NotBlank String name) {
        }

        @GetMapping("/probe/api-exception")
        void apiException() {
            throw new ApiException(ErrorCode.BOOKING_NOT_FOUND, "Booking gone");
        }

        @PostMapping("/probe/validate")
        void validate(@Valid @RequestBody ProbeBody body) {
            // reached only when body is valid
        }

        @GetMapping("/probe/typed/{id}")
        void typed(@PathVariable Long id) {
            // triggers MethodArgumentTypeMismatchException for non-numeric input
        }

        @GetMapping("/probe/data-integrity")
        void dataIntegrity() {
            throw new DataIntegrityViolationException("duplicate key");
        }

        @GetMapping("/probe/optimistic")
        void optimistic() {
            throw new ObjectOptimisticLockingFailureException(Object.class, 1L);
        }

        @GetMapping("/probe/access-denied")
        void accessDenied() {
            throw new AccessDeniedException("nope");
        }

        @GetMapping("/probe/boom")
        void boom() {
            throw new IllegalStateException("kaboom with secret internals");
        }
    }
}
