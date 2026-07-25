package in.maturfpark.service;

import in.maturfpark.domain.entity.AdminUser;
import in.maturfpark.domain.repository.AdminUserRepository;
import in.maturfpark.dto.response.AdminLoginResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.JwtTokenProvider;
import in.maturfpark.support.TestFixtures;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("AdminAuthService")
class AdminAuthServiceTest {

    @Mock private AdminUserRepository adminUserRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenProvider tokenProvider;

    @InjectMocks
    private AdminAuthService adminAuthService;

    @BeforeEach
    void setUp() {
        when(tokenProvider.generateToken(anyLong(), anyString(), anyString())).thenReturn("admin-jwt");
        when(tokenProvider.expirationSeconds()).thenReturn(3600L);
    }

    @Test
    @DisplayName("issues a token and summary for valid admin credentials")
    void loginSucceeds() {
        AdminUser admin = TestFixtures.admin().build();
        when(adminUserRepository.findByUsername(TestFixtures.VALID_MOBILE)).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches(eq(TestFixtures.VALID_PASSWORD), anyString())).thenReturn(true);

        AdminLoginResponse response = adminAuthService.login(TestFixtures.adminLoginRequest());

        assertThat(response.accessToken()).isEqualTo("admin-jwt");
        assertThat(response.user().role()).isEqualTo("SUPER_ADMIN");
        assertThat(admin.getLastLoginAt()).isNotNull();
    }

    @Test
    @DisplayName("rejects a wrong password with UNAUTHORIZED")
    void rejectsWrongPassword() {
        AdminUser admin = TestFixtures.admin().build();
        when(adminUserRepository.findByUsername(anyString())).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches(anyString(), anyString())).thenReturn(false);

        assertThatThrownBy(() -> adminAuthService.login(TestFixtures.adminLoginRequest()))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("rejects an inactive admin account with UNAUTHORIZED")
    void rejectsInactiveAdmin() {
        AdminUser admin = TestFixtures.admin().active(false).build();
        when(adminUserRepository.findByUsername(anyString())).thenReturn(Optional.of(admin));

        assertThatThrownBy(() -> adminAuthService.login(TestFixtures.adminLoginRequest()))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }

    @Test
    @DisplayName("rejects an unknown username with UNAUTHORIZED")
    void rejectsUnknownUsername() {
        when(adminUserRepository.findByUsername(anyString())).thenReturn(Optional.empty());

        assertThatThrownBy(() -> adminAuthService.login(TestFixtures.adminLoginRequest()))
                .isInstanceOf(ApiException.class)
                .extracting(e -> ((ApiException) e).getErrorCode())
                .isEqualTo(ErrorCode.UNAUTHORIZED);
    }
}
