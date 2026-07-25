package in.maturfpark.controller.publicapi;

import com.fasterxml.jackson.databind.ObjectMapper;
import in.maturfpark.domain.enums.OtpPurpose;
import in.maturfpark.dto.request.RegisterRequest;
import in.maturfpark.dto.request.UserLoginRequest;
import in.maturfpark.dto.request.VerifyOtpRequest;
import in.maturfpark.dto.response.AuthResponse;
import in.maturfpark.dto.response.OtpChallengeResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.exception.GlobalExceptionHandler;
import in.maturfpark.service.UserAuthService;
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
@DisplayName("AuthController")
class AuthControllerTest {

    private final ObjectMapper json = new ObjectMapper();

    @Mock private UserAuthService userAuthService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(userAuthService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    @DisplayName("POST /api/v1/auth/register returns 201 with an OTP challenge")
    void registerReturnsChallenge() throws Exception {
        when(userAuthService.register(any(RegisterRequest.class))).thenReturn(
                OtpChallengeResponse.builder().message("sent").purpose(OtpPurpose.REGISTRATION)
                        .expiresInSeconds(300).resendAvailableInSeconds(60).build());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                new RegisterRequest("Test Player", "9876543210", "Password@123"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.purpose").value("REGISTRATION"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/register rejects an invalid mobile with 400")
    void registerRejectsInvalidMobile() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                new RegisterRequest("Test Player", "123", "Password@123"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login returns 200 with a token")
    void loginReturnsToken() throws Exception {
        when(userAuthService.login(any(UserLoginRequest.class))).thenReturn(
                AuthResponse.builder().accessToken("jwt").expiresIn(3600).build());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                new UserLoginRequest("9876543210", "Password@123"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("jwt"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/login maps invalid credentials to 401")
    void loginUnauthorized() throws Exception {
        when(userAuthService.login(any(UserLoginRequest.class)))
                .thenThrow(new ApiException(ErrorCode.UNAUTHORIZED, "Invalid mobile or password"));

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                new UserLoginRequest("9876543210", "wrong-pass"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    @DisplayName("POST /api/v1/auth/verify-otp rejects a malformed OTP with 400")
    void verifyOtpRejectsBadFormat() throws Exception {
        mockMvc.perform(post("/api/v1/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(
                                new VerifyOtpRequest("9876543210", "12")))) // not 6 digits
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
    }
}
