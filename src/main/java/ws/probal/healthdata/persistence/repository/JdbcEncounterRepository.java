package ws.probal.healthdata.persistence.repository;

import java.util.List;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.EncounterRepository;
import ws.probal.healthdata.domain.encounter.EncounterClass;
import ws.probal.healthdata.domain.encounter.EncounterRecord;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** SQL for encounters. */
@Repository
class JdbcEncounterRepository implements EncounterRepository {

    static final String FIND_BY_PATIENT = """
            SELECT encounter_id, encounter_class, started_at, ended_at, reason
              FROM encounter
             WHERE patient_id = :patientId
             ORDER BY started_at DESC, encounter_id DESC
             LIMIT :rowLimit
            """;

    private final JdbcClient jdbcClient;

    JdbcEncounterRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Bounded<EncounterRecord> findByPatient(long patientId, ResultLimit limit) {
        List<EncounterRecord> rows = jdbcClient.sql(FIND_BY_PATIENT)
                .param("patientId", patientId)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> new EncounterRecord(
                        row.getLong("encounter_id"),
                        Columns.value(row, "encounter_class", EncounterClass.class),
                        Columns.instant(row, "started_at"),
                        Columns.instant(row, "ended_at"),
                        row.getString("reason")))
                .list();
        return Bounded.of(rows, limit);
    }
}
