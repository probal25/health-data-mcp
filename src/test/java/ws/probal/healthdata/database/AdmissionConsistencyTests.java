package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ws.probal.healthdata.support.DatabaseTest;

/** Rules spanning encounter and admission, which triggers check at commit. */
class AdmissionConsistencyTests extends DatabaseTest {

    private static final String DISCHARGE_ADMISSION =
            "UPDATE admission SET discharged_at = '2026-05-14 10:00Z', discharge_disposition = 'HOME'";
    private static final String END_ENCOUNTER = "UPDATE encounter SET ended_at = '2026-05-14 10:00Z'";

    private long patientId;

    @BeforeEach
    void insertPatient() throws SQLException {
        patientId = patient().insertReturning(loader, "patient_id");
    }

    @ParameterizedTest
    @ValueSource(strings = {"OUTPATIENT", "EMERGENCY"})
    void rejectsAdmissionForNonInpatientEncounter(String encounterClass) throws SQLException {
        long encounterId = encounter(patientId).with("encounter_class", literal(encounterClass))
                .insertReturning(loader, "encounter_id");

        assertViolation(() -> admission(encounterId).insert(loader),
                CHECK_VIOLATION, "ck_admission_requires_inpatient_encounter");
    }

    @Test
    void rejectsChangingTheClassOfAnAdmittedEncounter() throws SQLException {
        admitPatient();

        assertViolation(() -> execute(loader, "UPDATE encounter SET encounter_class = 'EMERGENCY'"),
                CHECK_VIOLATION, "ck_admission_requires_inpatient_encounter");
    }

    @Test
    void inpatientEncounterMayLackAnAdmission() throws SQLException {
        inpatientEncounter(patientId, "2026-05-11 09:00Z", null).insert(loader);

        assertThatCode(() -> execute(loader, END_ENCOUNTER)).doesNotThrowAnyException();
    }

    @Test
    void rejectsAdmissionBeforeTheEncounterStarts() throws SQLException {
        long encounterId = inpatientEncounter(patientId, "2026-05-11 09:00Z", null)
                .insertReturning(loader, "encounter_id");

        assertViolation(() -> admission(encounterId).change("admitted_at='2026-05-11 08:59Z'").insert(loader),
                CHECK_VIOLATION, "ck_admission_admitted_after_encounter_start");
        assertThatCode(() -> admission(encounterId).change("admitted_at='2026-05-11 09:00Z'").insert(loader))
                .doesNotThrowAnyException();
        assertViolation(() -> execute(loader, "UPDATE encounter SET started_at = '2026-05-11 09:01Z'"),
                CHECK_VIOLATION, "ck_admission_admitted_after_encounter_start");
    }

    @Test
    void dischargesWhenBothTablesChangeInOneTransaction() throws SQLException {
        admitPatient();

        loader.setAutoCommit(false);
        execute(loader, DISCHARGE_ADMISSION);
        execute(loader, END_ENCOUNTER);
        loader.commit();

        assertThat(queryLong(loader, "SELECT count(*) FROM admission WHERE discharged_at IS NOT NULL"))
                .isOne();
    }

    @ParameterizedTest
    @ValueSource(strings = {DISCHARGE_ADMISSION, END_ENCOUNTER})
    void rejectsDischargeThatChangesOnlyOneTable(String onlyChange) throws SQLException {
        admitPatient();
        loader.setAutoCommit(false);

        execute(loader, onlyChange);

        assertViolation(loader::commit, CHECK_VIOLATION, "ck_admission_discharge_matches_encounter_end");
    }

    @Test
    void rejectsDifferentDischargeAndEndTimes() throws SQLException {
        admitPatient();
        loader.setAutoCommit(false);

        execute(loader, DISCHARGE_ADMISSION);
        execute(loader, "UPDATE encounter SET ended_at = '2026-05-14 10:01Z'");

        assertViolation(loader::commit, CHECK_VIOLATION, "ck_admission_discharge_matches_encounter_end");
    }

    @Test
    void checksTheStateAtCommitRatherThanEachStatement() throws SQLException {
        long encounterId = encounter(patientId).insertReturning(loader, "encounter_id");
        loader.setAutoCommit(false);

        admission(encounterId).insert(loader);
        execute(loader, "UPDATE encounter SET encounter_class = 'INPATIENT'");

        assertThatCode(loader::commit).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @ValueSource(ints = {Connection.TRANSACTION_REPEATABLE_READ, Connection.TRANSACTION_SERIALIZABLE})
    void rejectsAdmissionWritesAboveReadCommitted(int isolation) throws SQLException {
        long encounterId = inpatientEncounter(patientId, "2026-05-11 09:00Z", null)
                .insertReturning(loader, "encounter_id");
        loader.setTransactionIsolation(isolation);

        assertViolation(() -> admission(encounterId).insert(loader),
                INVALID_TRANSACTION_STATE, "ck_admission_requires_read_committed");
        assertViolation(() -> execute(loader, END_ENCOUNTER),
                INVALID_TRANSACTION_STATE, "ck_admission_requires_read_committed");
        assertThatCode(() -> execute(loader, "UPDATE encounter SET reason = 'Review'"))
                .doesNotThrowAnyException();
    }

    private void admitPatient() throws SQLException {
        long encounterId = inpatientEncounter(patientId, "2026-05-11 09:00Z", null)
                .insertReturning(loader, "encounter_id");
        admission(encounterId).insert(loader);
    }
}
