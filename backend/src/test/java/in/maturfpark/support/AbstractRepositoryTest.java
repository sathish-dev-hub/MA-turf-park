package in.maturfpark.support;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.DockerClientFactory;

import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Base for repository slice tests. Runs against the real Testcontainers Postgres
 * (the schema uses Postgres-only features), keeping the shared JPA-slice wiring in
 * one place.
 *
 * <p>If Docker is not available on the machine/CI runner, the whole class is
 * skipped (not failed) via a {@code @BeforeAll} assumption — so {@code mvn test}
 * stays green in Docker-less environments and these tests execute wherever Docker
 * is present.</p>
 */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestContainer.class)
@ActiveProfiles("test")
public abstract class AbstractRepositoryTest {

    @BeforeAll
    static void requireDocker() {
        assumeTrue(DockerClientFactory.instance().isDockerAvailable(),
                "Docker is not available — skipping Testcontainers-backed repository tests");
    }
}
