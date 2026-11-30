package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ws.probal.healthdata.support.DatabaseTest;

/** Rules on single rows, and the inpatient overlap rule. */
class EncounterAndAdmissionConstraintTests extends DatabaseTest {

    private long patientId;

    @BeforeEach
    void insertPatient() throws SQLException {
        patientId = patient().insertReturning(loader, "patient_id");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            encounter_class='DAYCASE'                              | ck_encounter_class
            started_at='-infinity'                                 | ck_encounter_started_at_finite
            ended_at='infinity'                                    | ck_encounter_ended_at_finite
            ended_at='2026-05-11 08:59Z'                           | ck_encounter_period
            encounter_class='INPATIENT'; ended_at='2026-05-11 09:00Z' | ck_encounter_inpatient_duration
            reason=' '                                             | ck_encounter_reason_not_blank
            """)
    void rejectsInvalidEncounter(String change, String constraint) {
        assertViolation(() -> encounter(patientId).change(change).insert(loader), CHECK_VIOLATION, constraint);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            ended_at=NULL; reason=NULL
            encounter_class='EMERGENCY'; ended_at='2026-05-11 09:00Z'
            encounter_class='INPATIENT'; ended_at=NULL
            """)
    void acceptsValidEncounter(String change) {
        assertThatCode(() -> encounter(patientId).change(change).insert(loader)).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource(nullValues = "open", textBlock = """
            # starts inside, ends inside, contains, and open from inside the first stay
            2026-05-12 00:00Z, 2026-05-20 00:00Z
            2026-05-01 00:00Z, 2026-05-11 00:00Z
            2026-05-01 00:00Z, 2026-05-30 00:00Z
            2026-05-14 00:00Z, open
            2026-05-01 00:00Z, open
            """)
    void rejectsOverlappingInpatientStays(String startedAt, String endedAt) throws SQLException {
        inpatientEncounter(patientId, "2026-05-10 00:00Z", "2026-05-15 00:00Z").insert(loader);

        assertViolation(() -> inpatientEncounter(patientId, startedAt, endedAt).insert(loader),
                EXCLUSION_VIOLATION, "ex_encounter_inpatient_overlap");
    }

    @Test
    void openInpatientStayBlocksLaterStays() throws SQLException {
        inpatientEncounter(patientId, "2026-05-10 00:00Z", null).insert(loader);

        assertViolation(
                () -> inpatientEncounter(patientId, "2027-01-01 00:00Z", "2027-01-02 00:00Z").insert(loader),
                EXCLUSION_VIOLATION, "ex_encounter_inpatient_overlap");
        assertThatCode(
                () -> inpatientEncounter(patientId, "2026-05-01 00:00Z", "2026-05-10 00:00Z").insert(loader))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsBackToBackStaysOtherPatientsAndOtherClasses() throws SQLException {
        long otherPatientId = patient().change("mrn='SYN-000002'").insertReturning(loader, "patient_id");
        inpatientEncounter(patientId, "2026-05-10 00:00Z", "2026-05-15 00:00Z").insert(loader);

        assertThatCode(() -> {
            inpatientEncounter(patientId, "2026-05-15 00:00Z", "2026-05-18 00:00Z").insert(loader);
            inpatientEncounter(otherPatientId, "2026-05-12 00:00Z", "2026-05-13 00:00Z").insert(loader);
            encounter(patientId).change("started_at='2026-05-12 09:00Z'").insert(loader);
        }).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            admission_type='ROUTINE'                                     | ck_admission_type
            admission_source='GP'                                        | ck_admission_source
            ward=''                                                      | ck_admission_ward_not_blank
            admitted_at='-infinity'                                      | ck_admission_admitted_at_finite
            discharged_at='infinity'; discharge_disposition='HOME'       | ck_admission_discharged_at_finite
            discharged_at='2026-05-11 11:00Z'; discharge_disposition='HOME' | ck_admission_period
            discharged_at='2026-05-12 09:00Z'; discharge_disposition='AWAY' | ck_admission_discharge_disposition
            discharged_at='2026-05-12 09:00Z'                            | ck_admission_discharge_complete
            discharge_disposition='HOME'                                 | ck_admission_discharge_complete
            """)
    void rejectsInvalidAdmission(String change, String constraint) throws SQLException {
        long encounterId = inpatientEncounter(patientId, "2026-05-11 09:00Z", null)
                .insertReturning(loader, "encounter_id");

        assertViolation(() -> admission(encounterId).change(change).insert(loader), CHECK_VIOLATION, constraint);
    }

    @Test
    void allowsOnlyOneAdmissionPerEncounter() throws SQLException {
        long encounterId = inpatientEncounter(patientId, "2026-05-11 09:00Z", null)
                .insertReturning(loader, "encounter_id");
        admission(encounterId).insert(loader);

        assertViolation(() -> admission(encounterId).insert(loader), UNIQUE_VIOLATION, "pk_admission");
    }
}
