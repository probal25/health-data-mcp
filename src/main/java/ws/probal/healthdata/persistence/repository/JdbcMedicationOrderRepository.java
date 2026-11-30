package ws.probal.healthdata.persistence.repository;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import ws.probal.healthdata.application.repository.MedicationOrderRepository;
import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.medication.MedicationStatus;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** SQL for medication orders. */
@Repository
class JdbcMedicationOrderRepository implements MedicationOrderRepository {

    private static final String SELECT = """
            SELECT m.encounter_id, g.generic_name, g.strength, g.dosage_form, m.dose_amount,
                   m.dose_unit, m.route, m.frequency, m.status, m.ordered_at, m.start_date,
                   m.end_date
              FROM encounter e
              JOIN medication m ON m.encounter_id = e.encounter_id
              JOIN drug g ON g.drug_id = m.drug_id
             WHERE e.patient_id = :patientId
            """;

    private static final String NEWEST_FIRST =
            " ORDER BY m.ordered_at DESC, m.medication_id DESC LIMIT :rowLimit";

    static final String FIND_BY_PATIENT = SELECT + NEWEST_FIRST;

    static final String FIND_ACTIVE_BY_PATIENT =
            SELECT + " AND m.status = 'ACTIVE'" + NEWEST_FIRST;

    private final JdbcClient jdbcClient;

    JdbcMedicationOrderRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Bounded<MedicationOrder> findByPatient(long patientId, ResultLimit limit) {
        return find(FIND_BY_PATIENT, patientId, limit);
    }

    @Override
    public Bounded<MedicationOrder> findActiveByPatient(long patientId, ResultLimit limit) {
        return find(FIND_ACTIVE_BY_PATIENT, patientId, limit);
    }

    private Bounded<MedicationOrder> find(String sql, long patientId, ResultLimit limit) {
        return Bounded.of(jdbcClient.sql(sql)
                .param("patientId", patientId)
                .param("rowLimit", limit.value() + 1)
                .query((row, number) -> new MedicationOrder(
                        row.getLong("encounter_id"),
                        row.getString("generic_name"),
                        row.getString("strength"),
                        row.getString("dosage_form"),
                        row.getBigDecimal("dose_amount"),
                        row.getString("dose_unit"),
                        row.getString("route"),
                        row.getString("frequency"),
                        Columns.value(row, "status", MedicationStatus.class),
                        Columns.instant(row, "ordered_at"),
                        Columns.date(row, "start_date"),
                        Columns.date(row, "end_date")))
                .list(), limit);
    }
}
