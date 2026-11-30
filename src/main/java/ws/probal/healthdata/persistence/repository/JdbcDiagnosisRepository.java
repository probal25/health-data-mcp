package ws.probal.healthdata.persistence.repository;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.DiagnosisRepository;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRole;
import ws.probal.healthdata.domain.encounter.EncounterClass;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** SQL for diagnoses. */
@Repository
class JdbcDiagnosisRepository implements DiagnosisRepository {

    static final String FIND_BY_PATIENT = """
            SELECT d.encounter_id, e.encounter_class, e.started_at, d.diagnosis_code,
                   c.description, d.diagnosis_role, d.recorded_at
              FROM encounter e
              JOIN diagnosis d ON d.encounter_id = e.encounter_id
              JOIN diagnosis_code c ON c.diagnosis_code = d.diagnosis_code
             WHERE e.patient_id = :patientId
             ORDER BY d.recorded_at DESC, d.diagnosis_id DESC
             LIMIT :rowLimit
            """;

    private final JdbcClient jdbcClient;

    JdbcDiagnosisRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Bounded<DiagnosisRecord> findByPatient(long patientId, ResultLimit limit) {
        List<DiagnosisRecord> rows = jdbcClient.sql(FIND_BY_PATIENT)
                .param("patientId", patientId)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> new DiagnosisRecord(
                        row.getLong("encounter_id"),
                        Columns.value(row, "encounter_class", EncounterClass.class),
                        Columns.instant(row, "started_at"),
                        row.getString("diagnosis_code"),
                        row.getString("description"),
                        Columns.value(row, "diagnosis_role", DiagnosisRole.class),
                        Columns.instant(row, "recorded_at")))
                .list();
        return Bounded.of(rows, limit);
    }
}
