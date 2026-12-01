package ws.probal.healthdata.loader.writer;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;

import ws.probal.healthdata.loader.catalog.CatalogDrug;
import ws.probal.healthdata.loader.model.SyntheticDataset;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticPatient;

/**
 * Inserts a dataset, reference data first. The database assigns every ID, so identity
 * sequences stay correct. The caller supplies the transaction.
 */
public final class SyntheticDataWriter {

    private final JdbcTemplate jdbc;

    public SyntheticDataWriter(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Returns the number of rows written to each table. */
    public Map<String, Integer> write(SyntheticDataset dataset) {
        Map<String, Integer> written = new LinkedHashMap<>();
        written.put("diagnosis_code", insert("""
                INSERT INTO diagnosis_code (diagnosis_code, description) VALUES (?, ?)
                """, dataset.diagnosisCodes().stream()
                .map(code -> row(code.code(), code.description()))
                .toList()));
        Map<String, Long> testIds = writeLabTests(dataset, written);
        Map<CatalogDrug, Long> drugIds = writeDrugs(dataset, written);
        Map<Long, SyntheticPatient> patients = writePatients(dataset, written);
        writeAssignments(dataset, patients, written);
        List<Placed> encounters = writeEncounters(patients, written);
        writeAdmissions(encounters, written);
        writeDiagnoses(encounters, written);
        writeLabResults(encounters, testIds, written);
        writeOrders(encounters, drugIds, written);
        return written;
    }

    private Map<String, Long> writeLabTests(SyntheticDataset dataset,
            Map<String, Integer> written) {
        List<Long> ids = insertReturningIds("""
                INSERT INTO lab_test (loinc_code, test_name, default_unit) VALUES (?, ?, ?)
                """, "lab_test_id", dataset.labTests().stream()
                .map(test -> row(test.loincCode(), test.name(), test.defaultUnit()))
                .toList());
        written.put("lab_test", ids.size());
        Map<String, Long> byCode = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            byCode.put(dataset.labTests().get(i).loincCode(), ids.get(i));
        }
        return byCode;
    }

    private Map<CatalogDrug, Long> writeDrugs(SyntheticDataset dataset,
            Map<String, Integer> written) {
        List<Long> ids = insertReturningIds("""
                INSERT INTO drug (generic_name, strength, dosage_form) VALUES (?, ?, ?)
                """, "drug_id", dataset.drugs().stream()
                .map(drug -> row(drug.genericName(), drug.strength(), drug.dosageForm()))
                .toList());
        written.put("drug", ids.size());
        Map<CatalogDrug, Long> byDrug = new HashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            byDrug.put(dataset.drugs().get(i), ids.get(i));
        }
        return byDrug;
    }

    private Map<Long, SyntheticPatient> writePatients(SyntheticDataset dataset,
            Map<String, Integer> written) {
        List<Long> ids = insertReturningIds("""
                INSERT INTO patient (mrn, given_name, family_name, date_of_birth, sex_at_birth)
                VALUES (?, ?, ?, ?, ?)
                """, "patient_id", dataset.patients().stream()
                .map(patient -> row(patient.mrn(), patient.givenName(), patient.familyName(),
                        patient.dateOfBirth(), patient.sexAtBirth().name()))
                .toList());
        written.put("patient", ids.size());
        Map<Long, SyntheticPatient> byId = new LinkedHashMap<>();
        for (int i = 0; i < ids.size(); i++) {
            byId.put(ids.get(i), dataset.patients().get(i));
        }
        return byId;
    }

    private void writeAssignments(SyntheticDataset dataset,
            Map<Long, SyntheticPatient> patients, Map<String, Integer> written) {
        Map<String, Long> byMrn = new HashMap<>();
        patients.forEach((id, patient) -> byMrn.put(patient.mrn(), id));
        written.put("patient_assignment", insert("""
                INSERT INTO patient_assignment (caller_id, patient_id) VALUES (?, ?)
                """, dataset.assignments().stream()
                // An unknown MRN gives no ID, which the database rejects.
                .map(assignment -> row(assignment.callerId(), byMrn.get(assignment.mrn())))
                .toList()));
    }

    private List<Placed> writeEncounters(Map<Long, SyntheticPatient> patients,
            Map<String, Integer> written) {
        List<SyntheticEncounter> encounters = new ArrayList<>();
        List<Object[]> rows = new ArrayList<>();
        patients.forEach((patientId, patient) -> patient.encounters().forEach(encounter -> {
            encounters.add(encounter);
            rows.add(row(patientId, encounter.encounterClass().name(),
                    time(encounter.startedAt()), time(encounter.endedAt()), encounter.reason()));
        }));
        List<Long> ids = insertReturningIds("""
                INSERT INTO encounter (patient_id, encounter_class, started_at, ended_at, reason)
                VALUES (?, ?, ?, ?, ?)
                """, "encounter_id", rows);
        written.put("encounter", ids.size());
        List<Placed> placed = new ArrayList<>();
        for (int i = 0; i < ids.size(); i++) {
            placed.add(new Placed(ids.get(i), encounters.get(i)));
        }
        return placed;
    }

    private void writeAdmissions(List<Placed> encounters, Map<String, Integer> written) {
        written.put("admission", insert("""
                INSERT INTO admission (encounter_id, admission_type, admission_source, ward,
                                       admitted_at, discharged_at, discharge_disposition)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, encounters.stream()
                .filter(placed -> placed.encounter().admission() != null)
                .map(placed -> {
                    var admission = placed.encounter().admission();
                    return row(placed.id(), admission.type().name(), admission.source().name(),
                            admission.ward(), time(admission.admittedAt()),
                            time(admission.dischargedAt()),
                            admission.disposition() == null ? null
                                    : admission.disposition().name());
                })
                .toList()));
    }

    private void writeDiagnoses(List<Placed> encounters, Map<String, Integer> written) {
        written.put("diagnosis", insert("""
                INSERT INTO diagnosis (encounter_id, diagnosis_code, diagnosis_role, recorded_at)
                VALUES (?, ?, ?, ?)
                """, children(encounters, SyntheticEncounter::diagnoses,
                (id, diagnosis) -> row(id, diagnosis.code(), diagnosis.role().name(),
                        time(diagnosis.recordedAt())))));
    }

    private void writeLabResults(List<Placed> encounters, Map<String, Long> testIds,
            Map<String, Integer> written) {
        written.put("lab_result", insert("""
                INSERT INTO lab_result (encounter_id, lab_test_id, status, value_numeric,
                                        value_text, result_unit, reference_low, reference_high,
                                        abnormal_flag, collected_at, resulted_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, children(encounters, SyntheticEncounter::labResults,
                (id, result) -> row(id, testIds.get(result.test().loincCode()),
                        result.status().name(), result.numericValue(), result.textValue(),
                        result.unit(), result.referenceLow(), result.referenceHigh(),
                        result.abnormalFlag() == null ? null : result.abnormalFlag().name(),
                        time(result.collectedAt()), time(result.resultedAt())))));
    }

    private void writeOrders(List<Placed> encounters, Map<CatalogDrug, Long> drugIds,
            Map<String, Integer> written) {
        written.put("medication", insert("""
                INSERT INTO medication (encounter_id, drug_id, dose_amount, dose_unit, route,
                                        frequency, status, ordered_at, start_date, end_date)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, children(encounters, SyntheticEncounter::orders, (id, order) -> {
            CatalogDrug drug = order.drug();
            return row(id, drugIds.get(drug), drug.doseAmount(), drug.doseUnit().text(),
                    drug.route().name(), drug.frequency().name(), order.status().name(),
                    time(order.orderedAt()), order.startDate(), order.endDate());
        })));
    }

    private static <T> List<Object[]> children(List<Placed> encounters,
            Function<SyntheticEncounter, List<T>> records, RowOf<T> rowOf) {
        return encounters.stream()
                .flatMap(placed -> records.apply(placed.encounter()).stream()
                        .map(record -> rowOf.apply(placed.id(), record)))
                .toList();
    }

    private int insert(String sql, List<Object[]> rows) {
        if (!rows.isEmpty()) {
            jdbc.batchUpdate(sql, rows);
        }
        return rows.size();
    }

    /** Inserts in one batch and returns the new IDs in the order of the rows. */
    private List<Long> insertReturningIds(String sql, String idColumn, List<Object[]> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        GeneratedKeyHolder keys = new GeneratedKeyHolder();
        jdbc.batchUpdate(
                connection -> connection.prepareStatement(sql, new String[] {idColumn}),
                new BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(PreparedStatement statement, int index)
                            throws SQLException {
                        Object[] values = rows.get(index);
                        for (int i = 0; i < values.length; i++) {
                            statement.setObject(i + 1, values[i]);
                        }
                    }

                    @Override
                    public int getBatchSize() {
                        return rows.size();
                    }
                },
                keys);
        List<Long> ids = keys.getKeyList().stream()
                .map(key -> ((Number) key.get(idColumn)).longValue())
                .toList();
        if (ids.size() != rows.size()) {
            throw new IllegalStateException("expected " + rows.size() + " new IDs in "
                    + idColumn + " but received " + ids.size());
        }
        return ids;
    }

    private static Object[] row(Object... values) {
        return Arrays.copyOf(values, values.length, Object[].class);
    }

    private static Object time(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    /** An encounter together with the ID the database gave it. */
    private record Placed(long id, SyntheticEncounter encounter) {
    }

    @FunctionalInterface
    private interface RowOf<T> {
        Object[] apply(long encounterId, T record);
    }
}
