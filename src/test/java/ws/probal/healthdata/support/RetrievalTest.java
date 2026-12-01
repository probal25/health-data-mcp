package ws.probal.healthdata.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import ws.probal.healthdata.application.access.Caller;

/**
 * Base class for use-case tests: the real application on the shared migrated database.
 * Data is written as the loader role and read by the application as its read-only role.
 */
@SpringBootTest
public abstract class RetrievalTest extends DatabaseTest {

    protected static final Caller CALLER = Caller.forNewRequest("test-developer");

    @DynamicPropertySource
    static void applicationDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", () -> TestPostgres.APP);
        registry.add("spring.datasource.password", () -> TestPostgres.password(TestPostgres.APP));
    }
}
