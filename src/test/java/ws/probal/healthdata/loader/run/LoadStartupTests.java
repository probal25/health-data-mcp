package ws.probal.healthdata.loader.run;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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

/** Starts the real application: only the {@code load} profile writes data. */
@Testcontainers
class LoadStartupTests {

    @Container
    static final PostgreSQLContainer postgres = TestPostgres.create();

    @Test
    void onlyTheLoadProfileWritesData() throws SQLException {
        start("--spring.profiles.active=migrate");
        assertThat(patients()).isZero();

        start("--spring.profiles.active=load", "--healthdata.synthetic.size=small",
                "--healthdata.synthetic.as-of-date=2026-11-30");
        assertThat(patients()).isEqualTo(50);

        assertThatThrownBy(() -> start("--spring.profiles.active=load"))
                .hasStackTraceContaining(DatabaseNotEmptyException.class.getName());
        assertThat(patients()).isEqualTo(50);
    }

    /** Passwords are given under the names used in {@code .env}, to test the profiles' wiring. */
    private static void start(String... extraArguments) {
        List<String> arguments = new ArrayList<>(List.of(
                "--spring.datasource.url=" + postgres.getJdbcUrl(),
                "--DB_APP_PASSWORD=" + TestPostgres.password(TestPostgres.APP),
                "--DB_OWNER_PASSWORD=" + TestPostgres.password(TestPostgres.OWNER),
                "--DB_LOADER_PASSWORD=" + TestPostgres.password(TestPostgres.LOADER)));
        arguments.addAll(List.of(extraArguments));

        try (ConfigurableApplicationContext context = SpringApplication.run(
                HealthDataMcpApplication.class, arguments.toArray(String[]::new))) {
            assertThat(context.isRunning()).isTrue();
        }
    }

    private static long patients() throws SQLException {
        try (Connection admin = TestPostgres.connect(postgres, TestPostgres.ADMIN)) {
            return Long.parseLong(
                    DatabaseTest.queryString(admin, "SELECT count(*) FROM patient"));
        }
    }
}
