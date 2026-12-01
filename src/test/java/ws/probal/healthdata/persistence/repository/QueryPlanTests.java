package ws.probal.healthdata.persistence.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import ws.probal.healthdata.domain.access.ReadScope;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.TestPostgres;

/**
 * No patient query may scan a whole clinical table. The planner prefers sequential scans
 * on small tables, so each plan is taken on generated rows with fresh statistics.
 */
class QueryPlanTests extends DatabaseTest {

    private static final int PATIENTS = 2000;
    private static final int ENCOUNTERS_PER_PATIENT = 10;

    @BeforeEach
    void generatedRows() throws SQLException {
        execute(loader, """
                INSERT INTO patient (mrn, given_name, family_name, date_of_birth, sex_at_birth)
                SELECT 'SYN-' || lpad(n::text, 6, '0'), 'Given', 'Family', DATE '1980-01-01',
                       'UNKNOWN'
                  FROM generate_series(1, %d) n
                """.formatted(PATIENTS));
        // Every second encounter is an inpatient stay. With only a few thousand admissions,
        // reading that whole table is cheaper than using its primary key.
        execute(loader, """
                INSERT INTO encounter (patient_id, encounter_class, started_at, ended_at)
                SELECT p.patient_id,
                       CASE WHEN n %% 2 = 1 THEN 'INPATIENT' ELSE 'OUTPATIENT' END,
                       TIMESTAMPTZ '2020-01-01 00:00Z' + n * INTERVAL '30 days',
                       TIMESTAMPTZ '2020-01-01 01:00Z' + n * INTERVAL '30 days'
                  FROM patient p CROSS JOIN generate_series(1, %d) n
                """.formatted(ENCOUNTERS_PER_PATIENT));
        execute(loader, """
                INSERT INTO admission (encounter_id, admission_type, admission_source, ward,
                                       admitted_at, discharged_at, discharge_disposition)
                SELECT encounter_id, 'ELECTIVE', 'HOME', 'Ward', started_at, ended_at, 'HOME'
                  FROM encounter
                 WHERE encounter_class = 'INPATIENT'
                """);
        diagnosisCode().insert(loader);
        labTest().insert(loader);
        drug().insert(loader);
        execute(loader, """
                INSERT INTO diagnosis (encounter_id, diagnosis_code, diagnosis_role, recorded_at)
                SELECT encounter_id, 'E11.9', 'PRIMARY', started_at FROM encounter
                """);
        execute(loader, """
                INSERT INTO lab_result (encounter_id, lab_test_id, status, collected_at)
                SELECT encounter_id, 1, 'PENDING', started_at + n * INTERVAL '1 minute'
                  FROM encounter CROSS JOIN generate_series(1, 3) n
                """);
        execute(loader, """
                INSERT INTO medication (encounter_id, drug_id, dose_amount, dose_unit, route,
                                        frequency, status, ordered_at, start_date)
                SELECT encounter_id, 1, 1, 'mg', 'ORAL', 'DAILY', 'ACTIVE', started_at,
                       started_at::date
                  FROM encounter
                """);
        execute(loader, """
                INSERT INTO patient_assignment (caller_id, patient_id)
                SELECT 'clinician-' || (patient_id % 20), patient_id FROM patient
                """);
        try (Connection owner = connect(TestPostgres.OWNER)) {
            execute(owner, "ANALYZE " + TABLES + ", patient_assignment");
        }
    }

    static Stream<Arguments> repositoryQueries() {
        DateRange range = new DateRange(LocalDate.parse("2020-01-01"),
                LocalDate.parse("2021-01-01"));
        Object start = Columns.parameter(range.startInclusive().orElseThrow());
        Object end = Columns.parameter(range.endExclusive().orElseThrow());
        Map<String, Object> patient = Map.of("patientId", 1000L);
        Map<String, Object> page = Map.of("patientId", 1000L, "rowLimit", 21);

        return Stream.of(
                query("patient", JdbcPatientRepository.FIND_BY_ID, patient),
                query("patient by MRN",
                        JdbcPatientRepository.findByMrnSql(new ReadScope.Everyone()),
                        Map.of("mrn", "SYN-001000")),
                query("assigned patient by MRN",
                        JdbcPatientRepository.findByMrnSql(
                                new ReadScope.AssignedTo("clinician-0")),
                        Map.of("mrn", "SYN-001000", "callerId", "clinician-0")),
                query("assignment check", JdbcAssignmentRepository.IS_ASSIGNED,
                        Map.of("patientId", 1000L, "callerId", "clinician-0")),
                query("encounters", JdbcEncounterRepository.FIND_BY_PATIENT, page),
                query("ongoing admission", JdbcAdmissionRepository.FIND_ONGOING, patient),
                query("admissions", JdbcAdmissionRepository.historySql(DateRange.unbounded()),
                        page),
                query("admissions in a range", JdbcAdmissionRepository.historySql(range),
                        Map.of("patientId", 1000L, "rowLimit", 21,
                                "startInclusive", start, "endExclusive", end)),
                query("diagnoses", JdbcDiagnosisRepository.FIND_BY_PATIENT, page),
                query("lab results", JdbcLabResultRepository.FIND_BY_PATIENT, page),
                query("results of one test", JdbcLabResultRepository.FIND_BY_PATIENT_AND_TEST,
                        Map.of("patientId", 1000L, "rowLimit", 21, "loincCode", "4548-4")),
                query("medication orders", JdbcMedicationOrderRepository.FIND_BY_PATIENT, page),
                query("active orders", JdbcMedicationOrderRepository.FIND_ACTIVE_BY_PATIENT,
                        page));
    }

    private static Arguments query(String name, String sql, Map<String, Object> parameters) {
        return Arguments.of(name, sql, parameters);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("repositoryQueries")
    void patientQueryUsesIndexes(String name, String sql, Map<String, Object> parameters)
            throws SQLException {
        try (Connection app = connect(TestPostgres.APP)) {
            JdbcClient jdbcClient = JdbcClient.create(new SingleConnectionDataSource(app, true));

            String plan = String.join("\n", jdbcClient.sql("EXPLAIN " + sql)
                    .params(parameters)
                    .query(String.class)
                    .list());

            assertThat(plan).as(plan).doesNotContainPattern(
                    "Seq Scan on (patient|patient_assignment|encounter|admission|diagnosis|lab_result"
                    + "|medication)\\b");
        }
    }
}
