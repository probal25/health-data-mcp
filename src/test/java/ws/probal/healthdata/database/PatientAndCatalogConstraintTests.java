package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.sql.SQLException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ws.probal.healthdata.support.DatabaseTest;

class PatientAndCatalogConstraintTests extends DatabaseTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            mrn='000001'                 | ck_patient_mrn_format
            mrn='SYN-00001'              | ck_patient_mrn_format
            mrn='SYN-0000001'            | ck_patient_mrn_format
            mrn='syn-000001'             | ck_patient_mrn_format
            mrn='SYN-00000A'             | ck_patient_mrn_format
            given_name=''                | ck_patient_given_name_not_blank
            family_name='   '            | ck_patient_family_name_not_blank
            family_name=E'\\t\\n'        | ck_patient_family_name_not_blank
            date_of_birth='1899-12-31'   | ck_patient_date_of_birth_min
            date_of_birth='infinity'     | ck_patient_date_of_birth_finite
            date_of_birth='-infinity'    | ck_patient_date_of_birth_finite
            sex_at_birth='female'        | ck_patient_sex_at_birth
            """)
    void rejectsInvalidPatient(String change, String constraint) {
        assertViolation(() -> patient().change(change).insert(loader), CHECK_VIOLATION, constraint);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            sex_at_birth='MALE'
            sex_at_birth='UNKNOWN'
            date_of_birth='1900-01-01'
            date_of_birth=(now() AT TIME ZONE 'UTC')::date
            """)
    void acceptsValidPatient(String change) {
        assertThatCode(() -> patient().change(change).insert(loader)).doesNotThrowAnyException();
    }

    @Test
    void rejectsDuplicateMrn() throws SQLException {
        patient().insert(loader);

        assertViolation(() -> patient().insert(loader), UNIQUE_VIOLATION, "uq_patient_mrn");
    }

    @ParameterizedTest
    @CsvSource({"Pacific/Kiritimati", "Etc/GMT+12"})
    void rejectsBirthDateAfterTodayInUtcWhateverTheSessionTimeZone(String zone) throws SQLException {
        execute(loader, "SET TIME ZONE '" + zone + "'");

        assertViolation(
                () -> patient().change("date_of_birth=(now() AT TIME ZONE 'UTC')::date + 1").insert(loader),
                CHECK_VIOLATION, "ck_patient_date_of_birth_not_future");
        assertThatCode(
                () -> patient().change("date_of_birth=(now() AT TIME ZONE 'UTC')::date").insert(loader))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsChangingBirthDateToTheFuture() throws SQLException {
        patient().insert(loader);

        assertViolation(
                () -> execute(loader, "UPDATE patient SET date_of_birth = DATE '2999-01-01'"),
                CHECK_VIOLATION, "ck_patient_date_of_birth_not_future");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            diagnosis_code=' ' | ck_diagnosis_code_code_not_blank
            description=''     | ck_diagnosis_code_description_not_blank
            """)
    void rejectsInvalidDiagnosisCode(String change, String constraint) {
        assertViolation(() -> diagnosisCode().change(change).insert(loader), CHECK_VIOLATION, constraint);
    }

    @Test
    void rejectsDuplicateDiagnosisCode() throws SQLException {
        diagnosisCode().insert(loader);

        assertViolation(() -> diagnosisCode().insert(loader), UNIQUE_VIOLATION, "pk_diagnosis_code");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            loinc_code=''     | ck_lab_test_loinc_code_not_blank
            test_name=' '     | ck_lab_test_test_name_not_blank
            default_unit=''   | ck_lab_test_default_unit_not_blank
            """)
    void rejectsInvalidLabTest(String change, String constraint) {
        assertViolation(() -> labTest().change(change).insert(loader), CHECK_VIOLATION, constraint);
    }

    @Test
    void labTestUnitIsOptionalAndLoincCodeIsUnique() throws SQLException {
        labTest().change("default_unit=NULL").insert(loader);

        assertViolation(() -> labTest().insert(loader), UNIQUE_VIOLATION, "uq_lab_test_loinc_code");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            generic_name=''  | ck_drug_generic_name_not_blank
            strength=' '     | ck_drug_strength_not_blank
            dosage_form=''   | ck_drug_dosage_form_not_blank
            rxnorm_code=''   | ck_drug_rxnorm_code_not_blank
            """)
    void rejectsInvalidDrug(String change, String constraint) {
        assertViolation(() -> drug().change(change).insert(loader), CHECK_VIOLATION, constraint);
    }

    @Test
    void rejectsSameDrugProductIgnoringCase() throws SQLException {
        drug().insert(loader);

        assertViolation(
                () -> drug().change("generic_name='METFORMIN'; strength='500 MG'; dosage_form='oral tablet'")
                        .insert(loader),
                UNIQUE_VIOLATION, "uq_drug_product");
        assertThatCode(() -> drug().change("strength='850 mg'").insert(loader)).doesNotThrowAnyException();
    }

    @Test
    void rxNormCodeIsOptionalButUnique() throws SQLException {
        drug().insert(loader);
        drug().change("strength='850 mg'").insert(loader);
        drug().change("strength='1 g'; rxnorm_code='TEST-1'").insert(loader);

        assertViolation(
                () -> drug().change("strength='2 g'; rxnorm_code='TEST-1'").insert(loader),
                UNIQUE_VIOLATION, "uq_drug_rxnorm_code");
    }
}
