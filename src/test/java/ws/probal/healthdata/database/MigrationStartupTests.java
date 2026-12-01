package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import ws.probal.healthdata.HealthDataMcpApplication;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.TestPostgres;

/** Starts the real application against an empty database, with and without migrating. */
@Testcontainers
class MigrationStartupTests {

    @Container
    static final PostgreSQLContainer postgres = TestPostgres.create();

    @Test
    void onlyTheMigrateProfileChangesTheSchema() throws SQLException {
        start();
        assertThat(publicTables()).isZero();

        start("--spring.profiles.active=migrate");
        assertThat(publicTables()).isEqualTo(12); // eleven tables and the Flyway history
        assertThat(appliedMigrations()).isEqualTo("1,2,3,4,5");
        assertThat(tableOwners()).isEqualTo(TestPostgres.OWNER);

        start("--spring.profiles.active=migrate");
        assertThat(appliedMigrations()).isEqualTo("1,2,3,4,5");
    }

    private static void start(String... extraArguments) {
        List<String> arguments = new ArrayList<>(List.of(
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--spring.datasource.password=" + TestPostgres.password(TestPostgres.APP),
                "--spring.flyway.password=" + TestPostgres.password(TestPostgres.OWNER)));
        arguments.addAll(List.of(extraArguments));

        try (ConfigurableApplicationContext context = SpringApplication.run(
                HealthDataMcpApplication.class, arguments.toArray(String[]::new))) {
            assertThat(context.isRunning()).isTrue();
        }
    }

    private static long publicTables() throws SQLException {
        return Long.parseLong(asAdmin("SELECT count(*) FROM pg_tables WHERE schemaname = 'public'"));
    }

    private static String appliedMigrations() throws SQLException {
        return asAdmin("""
                SELECT string_agg(version, ',' ORDER BY installed_rank)
                  FROM flyway_schema_history WHERE success
                """);
    }

    private static String tableOwners() throws SQLException {
        return asAdmin("SELECT string_agg(DISTINCT tableowner, ',') FROM pg_tables WHERE schemaname = 'public'");
    }

    private static String asAdmin(String sql) throws SQLException {
        try (Connection admin = TestPostgres.connect(postgres, TestPostgres.ADMIN)) {
            return DatabaseTest.queryString(admin, sql);
        }
    }
}
