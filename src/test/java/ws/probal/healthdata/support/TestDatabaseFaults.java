package ws.probal.healthdata.support;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;

import org.flywaydb.core.Flyway;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Ways to make a test database fail, and to wait until the failure can be observed. */
public final class TestDatabaseFaults {

    private static final Duration PATIENCE = Duration.ofSeconds(20);

    private TestDatabaseFaults() {
    }

    public static void migrate(PostgreSQLContainer postgres) {
        Flyway.configure()
                .dataSource(postgres.getJdbcUrl(), TestPostgres.OWNER,
                        TestPostgres.password(TestPostgres.OWNER))
                .load()
                .migrate();
    }

    /** The database keeps its connections open but answers nothing, until {@link #unpause}. */
    public static void pause(PostgreSQLContainer postgres) {
        postgres.getDockerClient().pauseContainerCmd(postgres.getContainerId()).exec();
    }

    public static void unpause(PostgreSQLContainer postgres) {
        postgres.getDockerClient().unpauseContainerCmd(postgres.getContainerId()).exec();
    }

    /** Waits until a query of the application is waiting for a lock. */
    public static void awaitBlockedQuery(PostgreSQLContainer postgres)
            throws SQLException, InterruptedException {
        long deadline = System.nanoTime() + PATIENCE.toNanos();
        try (Connection admin = TestPostgres.connect(postgres, TestPostgres.ADMIN);
                Statement statement = admin.createStatement()) {
            while (System.nanoTime() < deadline) {
                try (ResultSet blocked = statement.executeQuery("""
                        SELECT 1 FROM pg_stat_activity
                         WHERE usename = 'healthdata_app' AND wait_event_type = 'Lock'
                        """)) {
                    if (blocked.next()) {
                        return;
                    }
                }
                Thread.sleep(50);
            }
        }
        throw new AssertionError("No query of the application waited for a lock");
    }

    public static void dropApplicationConnections(PostgreSQLContainer postgres)
            throws SQLException {
        try (Connection admin = TestPostgres.connect(postgres, TestPostgres.ADMIN);
                Statement statement = admin.createStatement()) {
            statement.execute("""
                    SELECT pg_terminate_backend(pid) FROM pg_stat_activity
                     WHERE usename = 'healthdata_app'
                    """);
        }
    }
}
