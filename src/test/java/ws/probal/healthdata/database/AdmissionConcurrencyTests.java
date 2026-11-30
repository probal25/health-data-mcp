package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Duration;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.postgresql.PGConnection;

import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.TestPostgres;

/**
 * One transaction admits a patient while another makes the same encounter an outpatient
 * one. Each is valid alone, so only the row lock stops both from committing.
 */
@Timeout(30)
class AdmissionConcurrencyTests extends DatabaseTest {

    private static final String MAKE_OUTPATIENT = "UPDATE encounter SET encounter_class = 'OUTPATIENT'";
    private static final String RULE = "ck_admission_requires_inpatient_encounter";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    private Connection admitting;
    private Connection reclassifying;
    private long encounterId;

    @BeforeEach
    void openTransactions() throws SQLException {
        long patientId = patient().insertReturning(loader, "patient_id");
        encounterId = inpatientEncounter(patientId, "2026-05-11 09:00Z", null)
                .insertReturning(loader, "encounter_id");
        admitting = connect(TestPostgres.LOADER);
        admitting.setAutoCommit(false);
        reclassifying = connect(TestPostgres.LOADER);
        reclassifying.setAutoCommit(false);
    }

    @AfterEach
    void closeTransactions() throws SQLException {
        admitting.close();
        reclassifying.close();
        executor.shutdownNow();
    }

    @Test
    void admissionWaitsForAnEarlierClassChangeAndThenFails() throws Exception {
        admission(encounterId).insert(admitting);
        execute(reclassifying, MAKE_OUTPATIENT);

        Future<Void> admissionCommit = inBackground(admitting::commit);
        awaitBlocked(admitting, reclassifying);
        reclassifying.commit();

        assertViolation(() -> resultOf(admissionCommit), CHECK_VIOLATION, RULE);
        assertState("OUTPATIENT", 0);
    }

    @Test
    void classChangeWaitsForAnEarlierAdmissionCheckAndThenFails() throws Throwable {
        admission(encounterId).insert(admitting);
        // Runs the deferred check now, so its lock is held while the transaction stays open.
        execute(admitting, "SET CONSTRAINTS ALL IMMEDIATE");

        Future<Void> update = inBackground(() -> execute(reclassifying, MAKE_OUTPATIENT));
        awaitBlocked(reclassifying, admitting);
        admitting.commit();
        resultOf(update);

        assertViolation(reclassifying::commit, CHECK_VIOLATION, RULE);
        assertState("INPATIENT", 1);
    }

    private void assertState(String encounterClass, long admissions) throws SQLException {
        assertThat(queryString(loader, "SELECT encounter_class FROM encounter")).isEqualTo(encounterClass);
        assertThat(queryLong(loader, "SELECT count(*) FROM admission")).isEqualTo(admissions);
    }

    private interface SqlAction {
        void run() throws SQLException;
    }

    private Future<Void> inBackground(SqlAction action) {
        return executor.submit(() -> {
            action.run();
            return null;
        });
    }

    private static void resultOf(Future<Void> future) throws Throwable {
        try {
            future.get(10, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            throw e.getCause();
        }
    }

    private void awaitBlocked(Connection waiting, Connection holding) throws Exception {
        String sql = "SELECT %d = ANY (pg_blocking_pids(%d))".formatted(pid(holding), pid(waiting));
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!"t".equals(queryString(loader, sql))) {
            assertThat(System.nanoTime()).as("transaction should be waiting for a lock").isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    private static int pid(Connection connection) throws SQLException {
        return connection.unwrap(PGConnection.class).getBackendPID();
    }
}
