package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientNotAccessibleException;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.support.RetrievalTest;

/**
 * Caller by operation by patient, with the assignment policy of the {@code http} profile on
 * a real database. One pooled connection shows that recording never needs a second one.
 */
@ActiveProfiles("http")
@TestPropertySource(properties = "spring.datasource.hikari.maximum-pool-size=1")
class AuthorizationMatrixTests extends RetrievalTest {

    private static final long FIRST = 1;
    private static final long SECOND = 2;
    private static final long MISSING = 999;
    private static final ResultLimit LIMIT = ResultLimit.of(null);
    private static final LocalDate BORN = LocalDate.parse("1968-03-14");

    @Autowired
    PatientSearchService search;
    @Autowired
    PatientSummaryService summaries;
    @Autowired
    AdmissionService admissions;
    @Autowired
    DiagnosisService diagnoses;
    @Autowired
    LabResultService labResults;
    @Autowired
    MedicationOrderService medicationOrders;

    /** The first caller is assigned the first patient, the second caller the second. */
    @BeforeEach
    void twoPatients() throws SQLException {
        for (int number = 1; number <= 2; number++) {
            patient().with("mrn", literal(mrn(number))).insert(loader);
        }
        assignment("clinician-a", FIRST).insert(loader);
        assignment("clinician-b", SECOND).insert(loader);
    }

    private static String mrn(long number) {
        return "SYN-%06d".formatted(number);
    }

    private void read(Operation operation, Caller caller, long patientId) {
        switch (operation) {
            case PATIENT_SUMMARY -> summaries.summarise(caller, patientId);
            case ADMISSION_HISTORY ->
                    admissions.history(caller, patientId, DateRange.unbounded(), LIMIT);
            case DIAGNOSIS_HISTORY -> diagnoses.history(caller, patientId, LIMIT);
            case LAB_RESULTS -> labResults.history(caller, patientId, Optional.empty(), LIMIT);
            case MEDICATION_HISTORY -> medicationOrders.history(caller, patientId, LIMIT);
            case SEARCH_PATIENTS -> throw new IllegalArgumentException("searched separately");
        }
    }

    /** Caller, patient and whether reading is allowed. */
    private static final List<Object[]> CASES = List.of(
            new Object[] {"clinician-a", FIRST, true},
            new Object[] {"clinician-a", SECOND, false},
            new Object[] {"clinician-a", MISSING, false},
            new Object[] {"clinician-b", FIRST, false},
            new Object[] {"clinician-b", SECOND, true},
            new Object[] {"clinician-b", MISSING, false},
            new Object[] {"clinician-none", FIRST, false},
            new Object[] {"clinician-none", SECOND, false},
            new Object[] {"unknown", FIRST, false},
            // The identifier of the STDIO user has no special rights under this policy.
            new Object[] {"local-developer", FIRST, false});

    static Stream<Arguments> matrix() {
        return Stream.of(Operation.values())
                .filter(operation -> operation != Operation.SEARCH_PATIENTS)
                .flatMap(operation -> CASES.stream().map(row ->
                        Arguments.of(operation, row[0], row[1], row[2])));
    }

    @ParameterizedTest(name = "{0} by {1} on patient {2}: {3}")
    @MethodSource("matrix")
    void onlyAssignedPatientsAreReadAndEveryDecisionIsRecorded(Operation operation,
            String callerId, long patientId, boolean allowed) throws SQLException {
        Caller caller = Caller.forNewRequest(callerId);

        if (allowed) {
            read(operation, caller, patientId);
        } else {
            assertThatThrownBy(() -> read(operation, caller, patientId))
                    .isInstanceOf(PatientNotAccessibleException.class)
                    .hasMessage("Patient not found or not accessible");
        }

        assertThat(audit()).containsExactly(String.join(" ", callerId, operation.name(),
                String.valueOf(patientId), allowed ? "ALLOWED" : "DENIED",
                caller.requestId().toString()));
    }

    @ParameterizedTest(name = "search by {0} for patient {1}: {2}")
    @MethodSource("searches")
    void searchShowsOnlyAssignedPatients(String callerId, long patientId, boolean found)
            throws SQLException {
        Caller caller = Caller.forNewRequest(callerId);

        var matches = search.search(caller, Optional.of(mrn(patientId)), Optional.empty(),
                Optional.empty());

        assertThat(matches.items()).extracting(Patient::patientId)
                .containsExactlyElementsOf(found ? List.of(patientId) : List.of());
        assertThat(audit()).containsExactly(String.join(" ", callerId, "SEARCH_PATIENTS",
                found ? String.valueOf(patientId) : "-", found ? "ALLOWED" : "NO_MATCH",
                caller.requestId().toString()));
    }

    static Stream<Arguments> searches() {
        return CASES.stream().map(row -> Arguments.of(row[0], row[1], row[2]));
    }

    /** The limit and "more exist" count only patients the caller may read. */
    @Test
    void theSearchLimitCountsOnlyAssignedPatients() throws SQLException {
        // Eleven more namesakes sort before the assigned patient and belong to nobody.
        for (int number = 3; number <= 13; number++) {
            patient().with("mrn", literal(mrn(number))).with("given_name", "'Aaron'")
                    .insert(loader);
        }

        var matches = search.search(Caller.forNewRequest("clinician-a"), Optional.empty(),
                Optional.of("Testpatient"), Optional.of(BORN));

        assertThat(matches.items()).extracting(Patient::patientId).containsExactly(FIRST);
        assertThat(matches.truncated()).isFalse();

        for (long patientId = 3; patientId <= 12; patientId++) {
            assignment("clinician-a", patientId).insert(loader);
        }

        assertThat(search.search(Caller.forNewRequest("clinician-a"), Optional.empty(),
                Optional.of("Testpatient"), Optional.of(BORN)).truncated()).isTrue();
    }

    /** An assigned patient who does not exist cannot occur, because of the foreign key. */
    @Test
    void anAssignmentNeedsAnExistingPatient() {
        assertViolation(() -> assignment("clinician-a", MISSING).insert(loader),
                FOREIGN_KEY_VIOLATION, "fk_patient_assignment_patient");
    }

    private List<String> audit() throws SQLException {
        List<String> entries = new ArrayList<>();
        try (var owner = connect("healthdata_owner");
                var statement = owner.createStatement();
                var rows = statement.executeQuery("""
                        SELECT concat_ws(' ', caller_id, operation,
                                         coalesce(patient_id::text, '-'), outcome, request_id)
                          FROM access_audit
                         ORDER BY audit_id
                        """)) {
            while (rows.next()) {
                entries.add(rows.getString(1));
            }
        }
        return entries;
    }
}
