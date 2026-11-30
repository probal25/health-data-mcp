package ws.probal.healthdata.persistence.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.AdmissionRepository;
import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;

/** SQL for admissions. */
@Repository
class JdbcAdmissionRepository implements AdmissionRepository {

    private static final String SELECT = """
            SELECT a.encounter_id, a.admission_type, a.admission_source, a.ward,
                   a.admitted_at, a.discharged_at, a.discharge_disposition
              FROM encounter e
              JOIN admission a ON a.encounter_id = e.encounter_id
             WHERE e.patient_id = :patientId
            """;

    static final String FIND_ONGOING = SELECT + " AND a.discharged_at IS NULL";

    private final JdbcClient jdbcClient;

    JdbcAdmissionRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    /**
     * A stay overlaps the range when it began before the range ended and had not ended
     * before the range began. Only the bounds that exist are added to the query.
     */
    static String historySql(DateRange range) {
        StringBuilder sql = new StringBuilder(SELECT);
        if (range.to() != null) {
            sql.append(" AND a.admitted_at < :endExclusive");
        }
        if (range.from() != null) {
            sql.append(" AND (a.discharged_at IS NULL OR a.discharged_at >= :startInclusive)");
        }
        return sql.append(" ORDER BY a.admitted_at DESC, a.encounter_id DESC LIMIT :rowLimit")
                .toString();
    }

    @Override
    public Bounded<AdmissionRecord> findByPatient(long patientId, DateRange range,
            ResultLimit limit) {
        Map<String, Object> parameters = new LinkedHashMap<>();
        parameters.put("patientId", patientId);
        parameters.put("rowLimit", limit.value() + 1);
        range.startInclusive()
                .ifPresent(start -> parameters.put("startInclusive", Columns.parameter(start)));
        range.endExclusive()
                .ifPresent(end -> parameters.put("endExclusive", Columns.parameter(end)));

        return Bounded.of(jdbcClient.sql(historySql(range))
                .params(parameters)
                .query((row, number) -> admission(row))
                .list(), limit);
    }

    @Override
    public Optional<AdmissionRecord> findOngoing(long patientId) {
        return jdbcClient.sql(FIND_ONGOING)
                .param("patientId", patientId)
                .query((row, number) -> admission(row))
                .optional();
    }

    private static AdmissionRecord admission(ResultSet row) throws SQLException {
        return new AdmissionRecord(
                row.getLong("encounter_id"),
                Columns.value(row, "admission_type", AdmissionType.class),
                Columns.value(row, "admission_source", AdmissionSource.class),
                row.getString("ward"),
                Columns.instant(row, "admitted_at"),
                Columns.instant(row, "discharged_at"),
                Columns.value(row, "discharge_disposition", DischargeDisposition.class));
    }
}
