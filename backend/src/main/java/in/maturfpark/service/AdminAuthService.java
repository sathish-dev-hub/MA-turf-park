package in.maturfpark.service;

import in.maturfpark.domain.entity.AdminUser;
import in.maturfpark.domain.repository.AdminUserRepository;
import in.maturfpark.dto.request.AdminLoginRequest;
import in.maturfpark.dto.response.AdminLoginResponse;
import in.maturfpark.exception.ApiException;
import in.maturfpark.exception.ErrorCode;
import in.maturfpark.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;

@Service
@RequiredArgsConstructor
public class AdminAuthService {

    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider tokenProvider;

    @Transactional
    public AdminLoginResponse login(AdminLoginRequest request) {
        AdminUser admin = adminUserRepository.findByUsername(request.username())
                .filter(AdminUser::getActive)
                .orElseThrow(() -> new ApiException(ErrorCode.UNAUTHORIZED, "Invalid username or password"));

        if (!passwordEncoder.matches(request.password(), admin.getPasswordHash())) {
            throw new ApiException(ErrorCode.UNAUTHORIZED, "Invalid username or password");
        }

        admin.setLastLoginAt(OffsetDateTime.now());

        String token = tokenProvider.generateToken(admin.getId(), admin.getUsername(), admin.getRole().name());

        return AdminLoginResponse.builder()
                .accessToken(token)
                .expiresIn(tokenProvider.expirationSeconds())
                .user(AdminLoginResponse.AdminUserSummary.builder()
                        .id(admin.getId())
                        .username(admin.getUsername())
                        .fullName(admin.getFullName())
                        .role(admin.getRole().name())
                        .build())
                .build();
    }
}
