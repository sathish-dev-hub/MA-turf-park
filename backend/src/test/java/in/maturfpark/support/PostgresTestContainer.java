package in.maturfpark.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Shared PostgreSQL container definition. Imported by both the slice repository
 * tests ({@code @DataJpaTest}) and the full-context integration tests
 * ({@code @SpringBootTest}) so every DB-backed test runs against the same real
 * Postgres image the app targets in production.
 *
 * <p>The container is a Spring bean marked {@code @ServiceConnection}, so Spring
 * Boot auto-wires the datasource (url/username/password) from it — no manual
 * {@code @DynamicPropertySource} needed. Boot reuses a single container across
 * the test suite because the bean is a singleton in the test context.</p>
 *
 * <p>Requires Docker to be available on the machine/CI runner.</p>
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestContainer {

    @Bean
    @ServiceConnection
    @SuppressWarnings("resource") // lifecycle is managed by the Spring test context
    public PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"));
    }
}
