package in.maturfpark.config;

import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import in.maturfpark.domain.entity.AdminUser;
import in.maturfpark.domain.enums.AdminRole;
import in.maturfpark.domain.repository.AdminUserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
@EnableConfigurationProperties(AdminSeedProperties.class)
public class AdminSeeder implements CommandLineRunner {

	private final AdminUserRepository adminUserRepository;
	
	private final PasswordEncoder passwordEncoder;
	
	private final AdminSeedProperties seedProperties;

	@Override
	public void run(String... args) {
		try {
			if (!StringUtils.hasText(seedProperties.defaultMobile())
					|| !StringUtils.hasText(seedProperties.defaultPassword())) {
				log.error("app.admin.default-mobile / app.admin.default-password not configured — skipping admin seed");
				return;
			}
			if (adminUserRepository.existsByUsername(seedProperties.defaultMobile())) {
				return;
			}
			AdminUser admin = AdminUser.builder().username(seedProperties.defaultMobile())
					.passwordHash(passwordEncoder.encode(seedProperties.defaultPassword()))
					.fullName("MA Turf Park Admin").role(AdminRole.SUPER_ADMIN).active(true).build();
			adminUserRepository.save(admin);
			log.warn("Seeded default admin login (mobile '{}'). Change the password immediately.",
					seedProperties.defaultMobile());
		} catch (Exception exception) {
			throw exception;
		}

	}
}
