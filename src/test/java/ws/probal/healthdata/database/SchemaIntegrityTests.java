package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.TestPostgres;

/** Example data, references, required columns, record timestamps and indexes. */
class SchemaIntegrityTests extends DatabaseTest {

    @Test
    void loadsTheArchitectureExamples() throws SQLException {
        loadExamples(loader);

        assertThat(queryString(loader, """
                SELECT concat_ws(',',
                    (SELECT count(*) FROM patient), (SELECT count(*) FROM encounter),
                    (SELECT count(*) FROM admission), (SELECT count(*) FROM diagnosis_code),
                    (SELECT count(*) FROM diagnosis), (SELECT count(*) FROM lab_test),
                    (SELECT count(*) FROM lab_result), (SELECT count(*) FROM drug),
                    (SELECT count(*) FROM medication))
                """)).isEqualTo("2,3,1,4,5,4,6,4,4");
    }

    /** Updates one example row, so that only the reference is wrong. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            encounter  | patient_id     | 999   | fk_encounter_patient
            admission  | encounter_id   | 999   | fk_admission_encounter
            diagnosis  | encounter_id   | 999   | fk_diagnosis_encounter
            diagnosis  | diagnosis_code | 'X00' | fk_diagnosis_diagnosis_code
            lab_result | encounter_id   | 999   | fk_lab_result_encounter
            lab_result | lab_test_id    | 999   | fk_lab_result_lab_test
            medication | encounter_id   | 999   | fk_medication_encounter
            medication | drug_id        | 999   | fk_medication_drug
            """)
    void rejectsReferenceToMissingRow(String table, String column, String missing, String constraint)
            throws SQLException {
        loadExamples(loader);
        String update = "UPDATE %1$s SET %2$s = %3$s WHERE ctid = (SELECT min(ctid) FROM %1$s)"
                .formatted(table, column, missing);

        assertViolation(() -> execute(loader, update), FOREIGN_KEY_VIOLATION, constraint);
    }

    /** Run as the owner, because neither application role may delete at all. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            patient WHERE patient_id = 1                | fk_encounter_patient
            encounter WHERE encounter_id = 102          | fk_
            diagnosis_code WHERE diagnosis_code = 'I10' | fk_diagnosis_diagnosis_code
            lab_test WHERE lab_test_id = 1              | fk_lab_result_lab_test
            drug WHERE drug_id = 1                      | fk_medication_drug
            """)
    void restrictsDeletionOfReferencedRows(String target, String constraintPrefix) throws SQLException {
        loadExamples(loader);

        try (Connection owner = connect(TestPostgres.OWNER)) {
            assertThatThrownBy(() -> execute(owner, "DELETE FROM " + target))
                    .isInstanceOfSatisfying(SQLException.class,
                            error -> assertThat(error.getSQLState()).isEqualTo(RESTRICT_VIOLATION))
                    .hasMessageContaining(constraintPrefix);
        }
    }

    @Test
    void everyForeignKeyRestrictsDeletion() throws SQLException {
        assertThat(queryString(loader, """
                SELECT concat_ws(',', count(*), count(*) FILTER (WHERE confdeltype = 'r'))
                  FROM pg_constraint
                 WHERE contype = 'f' AND connamespace = 'public'::regnamespace
                """)).isEqualTo("9,9");
    }

    /** The audit log is not listed, because the loader has no right to it. */
    @Test
    void onlyTheListedColumnsAreOptional() throws SQLException {
        assertThat(queryString(loader, """
                SELECT string_agg(table_name || '.' || column_name, ',' ORDER BY table_name COLLATE "C",
                                  column_name COLLATE "C")
                  FROM information_schema.columns
                 WHERE table_schema = 'public' AND is_nullable = 'YES'
                   AND table_name <> 'flyway_schema_history'
                """).split(",")).containsExactly(
                        "admission.discharge_disposition", "admission.discharged_at",
                        "drug.rxnorm_code",
                        "encounter.ended_at", "encounter.reason",
                        "lab_result.abnormal_flag", "lab_result.reference_high", "lab_result.reference_low",
                        "lab_result.result_unit", "lab_result.resulted_at", "lab_result.value_numeric",
                        "lab_result.value_text",
                        "lab_test.default_unit",
                        "medication.end_date");
    }

    @Test
    void rejectsMissingRequiredValue() {
        assertSqlState(() -> patient().change("given_name=NULL").insert(loader), NOT_NULL_VIOLATION);
    }

    @ParameterizedTest
    @ValueSource(strings = {"patient", "encounter", "admission", "diagnosis_code", "diagnosis",
            "lab_test", "lab_result", "drug", "medication"})
    void maintainsUpdatedAt(String table) throws SQLException {
        loadExamples(loader);

        execute(loader, "UPDATE " + table + " SET created_at = created_at");

        assertThat(queryLong(loader, "SELECT count(*) FROM " + table + " WHERE updated_at <= created_at"))
                .isZero();
    }

    @Test
    void hasTheApprovedIndexes() throws SQLException {
        assertThat(queryLong(loader, """
                SELECT count(*) FROM pg_indexes
                 WHERE schemaname = 'public' AND indexname IN (
                    'uq_patient_mrn', 'ix_encounter_patient_started', 'uq_diagnosis_encounter_code',
                    'uq_diagnosis_primary_per_encounter', 'ix_lab_result_encounter_collected',
                    'ix_medication_encounter', 'uq_drug_product', 'uq_drug_rxnorm_code',
                    'uq_lab_test_loinc_code', 'ex_encounter_inpatient_overlap')
                """)).isEqualTo(10);
    }
}
