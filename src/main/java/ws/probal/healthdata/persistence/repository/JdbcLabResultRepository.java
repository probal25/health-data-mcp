package ws.probal.healthdata.persistence.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.LabResultRepository;
import ws.probal.healthdata.domain.lab.AbnormalFlag;
import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.lab.LabResultStatus;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** SQL for lab tests and results. */
@Repository
class JdbcLabResultRepository implements LabResultRepository {

    static final String FIND_TEST = """
            SELECT loinc_code, test_name
              FROM lab_test
             WHERE loinc_code = :loincCode
            """;

    static final String FIND_TESTS = """
            SELECT loinc_code, test_name
              FROM lab_test
             ORDER BY test_name, loinc_code
             LIMIT :rowLimit
            """;

    private static final String SELECT = """
            SELECT r.encounter_id, t.loinc_code, t.test_name, r.status, r.value_numeric,
                   r.value_text, r.result_unit, r.reference_low, r.reference_high,
                   r.abnormal_flag, r.collected_at, r.resulted_at
              FROM encounter e
              JOIN lab_result r ON r.encounter_id = e.encounter_id
              JOIN lab_test t ON t.lab_test_id = r.lab_test_id
             WHERE e.patient_id = :patientId
            """;

    private static final String NEWEST_FIRST =
            " ORDER BY r.collected_at DESC, r.lab_result_id DESC LIMIT :rowLimit";

    static final String FIND_BY_PATIENT = SELECT + NEWEST_FIRST;

    static final String FIND_BY_PATIENT_AND_TEST =
            SELECT + " AND t.loinc_code = :loincCode" + NEWEST_FIRST;

    private final JdbcClient jdbcClient;

    JdbcLabResultRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<LabTest> findTest(String loincCode) {
        return jdbcClient.sql(FIND_TEST)
                .param("loincCode", loincCode)
                .query((row, number) -> test(row))
                .optional();
    }

    @Override
    public Bounded<LabTest> findTests(ResultLimit limit) {
        return Bounded.of(jdbcClient.sql(FIND_TESTS)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> test(row))
                .list(), limit);
    }

    @Override
    public Bounded<LabResult> findByPatient(long patientId, ResultLimit limit) {
        return Bounded.of(jdbcClient.sql(FIND_BY_PATIENT)
                .param("patientId", patientId)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> result(row))
                .list(), limit);
    }

    @Override
    public Bounded<LabResult> findByPatientAndTest(long patientId, String loincCode,
            ResultLimit limit) {
        return Bounded.of(jdbcClient.sql(FIND_BY_PATIENT_AND_TEST)
                .param("patientId", patientId)
                .param("loincCode", loincCode)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> result(row))
                .list(), limit);
    }

    private static LabTest test(ResultSet row) throws SQLException {
        return new LabTest(row.getString("loinc_code"), row.getString("test_name"));
    }

    private static LabResult result(ResultSet row) throws SQLException {
        return new LabResult(
                row.getLong("encounter_id"),
                test(row),
                Columns.value(row, "status", LabResultStatus.class),
                row.getBigDecimal("value_numeric"),
                row.getString("value_text"),
                row.getString("result_unit"),
                row.getBigDecimal("reference_low"),
                row.getBigDecimal("reference_high"),
                Columns.value(row, "abnormal_flag", AbnormalFlag.class),
                Columns.instant(row, "collected_at"),
                Columns.instant(row, "resulted_at"));
    }
}
