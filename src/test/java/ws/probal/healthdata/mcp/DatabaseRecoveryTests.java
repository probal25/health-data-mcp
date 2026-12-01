package ws.probal.healthdata.mcp;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import ws.probal.healthdata.support.RunningServer;
import ws.probal.healthdata.support.TestDatabaseFaults;
import ws.probal.healthdata.support.TestPostgres;

/**
 * A database that stops answering, or drops its connections, while the server runs. The
 * server must report it in bounded time and work again without a restart.
 */
@Testcontainers
class DatabaseRecoveryTests {

    /** Longer than the socket timeout of the application, far shorter than forever. */
    private static final Duration LONGEST_WAIT = Duration.ofSeconds(30);

    private static final String FAILED = "The request could not be completed. Reference:";

    @Container
    static final PostgreSQLContainer postgres = TestPostgres.create();

    private static String listLabTests(int id) {
        return StdioProcessTests.callHealth(id).replace("check_health", "list_lab_tests");
    }

    @Test
    void aQueryRunningWhenTheDatabaseStopsAnsweringIsGivenUp() throws Exception {
        TestDatabaseFaults.migrate(postgres);
        try (RunningServer server = RunningServer.start(postgres.getJdbcUrl());
                Connection owner = TestPostgres.connect(postgres, TestPostgres.OWNER);
                Statement lock = owner.createStatement()) {
            server.send(listLabTests(1));
            assertThat(server.nextLine()).doesNotContain(FAILED);

            // The next query waits for this lock, so it is running when the database stops.
            owner.setAutoCommit(false);
            lock.execute("LOCK TABLE lab_test IN ACCESS EXCLUSIVE MODE");
            server.send(listLabTests(2));
            TestDatabaseFaults.awaitBlockedQuery(postgres);

            long started = System.nanoTime();
            TestDatabaseFaults.pause(postgres);
            try {
                assertThat(server.nextLine()).contains(FAILED);
                assertThat(Duration.ofNanos(System.nanoTime() - started)).isLessThan(LONGEST_WAIT);

                server.send(listLabTests(3));
                assertThat(server.nextLine()).contains(FAILED);
            } finally {
                TestDatabaseFaults.unpause(postgres);
            }
            owner.rollback();

            server.send(listLabTests(4));
            assertThat(server.nextLine()).doesNotContain(FAILED);
            server.closeInput();
            assertThat(server.exitCode()).as(server.errors()).isZero();
        }
    }

    /** What a database restart does to the connections the server holds. */
    @Test
    void droppedConnectionsAreReplaced() throws Exception {
        TestDatabaseFaults.migrate(postgres);
        try (RunningServer server = RunningServer.start(postgres.getJdbcUrl())) {
            server.send(listLabTests(1));
            assertThat(server.nextLine()).doesNotContain(FAILED);

            TestDatabaseFaults.dropApplicationConnections(postgres);
            // The pool checks a connection that was idle for more than half a second.
            Thread.sleep(1_000);

            server.send(listLabTests(2));
            assertThat(server.nextLine()).doesNotContain(FAILED);
            server.closeInput();
            assertThat(server.exitCode()).as(server.errors()).isZero();
        }
    }
}
