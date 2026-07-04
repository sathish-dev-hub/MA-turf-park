package in.maturfpark.config;

import in.maturfpark.domain.entity.AdminUser;
import in.maturfpark.domain.enums.AdminRole;
import in.maturfpark.domain.repository.AdminUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Seeds a default SUPER_ADMIN on first startup (bcrypt hash generated at
 * runtime so it is always valid). Admins sign in with their MOBILE NUMBER +
 * password — the mobile is stored in the {@code username} column. Credentials
 * are overridable via environment variables; change them in prod.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminSeeder implements CommandLineRunner {

	private final AdminUserRepository adminUserRepository;
	private final PasswordEncoder passwordEncoder;

	@Value("${app.admin.default-mobile:9655042238}")
	private String defaultMobile;

	@Value("${app.admin.default-password:Admin@123}")
	private String defaultPassword;

	@Override
	public void run(String... args) {
		if (adminUserRepository.existsByUsername(defaultMobile)) {
			return;
		}
		AdminUser admin = AdminUser.builder().username(defaultMobile)
				.passwordHash(passwordEncoder.encode(defaultPassword)).fullName("MA Turf Park Admin")
				.role(AdminRole.SUPER_ADMIN).active(true).build();
		adminUserRepository.save(admin);
		log.warn("Seeded default admin login (mobile '{}'). Change the password immediately in production.", defaultMobile);
	}
}
