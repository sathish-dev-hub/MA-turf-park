package in.maturfpark.support;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.DockerClientFactory;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base class for full-context integration tests. Boots the entire application
 * (real security filter chain, Flyway migrations, JPA) against a Testcontainers
 * PostgreSQL instance on a random port.
 *
 * <p>Subclasses get an injected {@code port} and should use TestRestTemplate or
 * WebTestClient to exercise real HTTP round-trips through the security chain.</p>
 *
 * <p>Skipped (not failed) when Docker is unavailable, so {@code mvn test} stays
 * green in Docker-less environments and runs fully wherever Docker is present.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(PostgresTestContainer.class)
public abstract class AbstractIntegrationTest {

    @BeforeAll
    static void requireDocker() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(),
                "Docker is not available — skipping Testcontainers-backed integration tests");
    }

    @LocalServerPort
    protected int port;

    @Autowired
    protected org.springframework.boot.test.web.client.TestRestTemplate rest;

    protected String url(String path) {
        return "http://localhost:" + port + path;
    }
}
