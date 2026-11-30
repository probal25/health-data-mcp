package ws.probal.healthdata.database;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ws.probal.healthdata.support.DatabaseTest;

/** Diagnoses, lab results and medication orders. */
class ClinicalRecordConstraintTests extends DatabaseTest {

    private long patientId;
    private long encounterId;
    private long labTestId;
    private long drugId;

    @BeforeEach
    void insertParents() throws SQLException {
        patientId = patient().insertReturning(loader, "patient_id");
        encounterId = encounter(patientId).insertReturning(loader, "encounter_id");
        diagnosisCode().insert(loader);
        diagnosisCode().change("diagnosis_code='I10'").insert(loader);
        labTestId = labTest().insertReturning(loader, "lab_test_id");
        drugId = drug().insertReturning(loader, "drug_id");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            diagnosis_role='TERTIARY' | ck_diagnosis_role
            recorded_at='infinity'    | ck_diagnosis_recorded_at_finite
            """)
    void rejectsInvalidDiagnosis(String change, String constraint) {
        assertViolation(() -> diagnosis(encounterId).change(change).insert(loader), CHECK_VIOLATION, constraint);
    }

    @Test
    void rejectsSameCodeTwiceInOneEncounter() throws SQLException {
        diagnosis(encounterId).insert(loader);

        assertViolation(() -> diagnosis(encounterId).change("diagnosis_role='SECONDARY'").insert(loader),
                UNIQUE_VIOLATION, "uq_diagnosis_encounter_code");
    }

    @Test
    void allowsOnePrimaryDiagnosisPerEncounter() throws SQLException {
        long otherEncounterId = encounter(patientId).insertReturning(loader, "encounter_id");
        diagnosis(encounterId).insert(loader);

        assertViolation(() -> diagnosis(encounterId).change("diagnosis_code='I10'").insert(loader),
                UNIQUE_VIOLATION, "uq_diagnosis_primary_per_encounter");
        assertThatCode(() -> {
            diagnosis(encounterId).change("diagnosis_code='I10'; diagnosis_role='SECONDARY'").insert(loader);
            diagnosis(otherEncounterId).insert(loader);
        }).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            status='PRELIMINARY'; value_numeric=NULL; result_unit=NULL; resulted_at=NULL | ck_lab_result_status
            value_numeric=NULL; result_unit=NULL                   | ck_lab_result_value_matches_status
            value_text='Negative'                                  | ck_lab_result_value_matches_status
            status='PENDING'; resulted_at=NULL                     | ck_lab_result_value_matches_status
            status='CANCELLED'; resulted_at=NULL                   | ck_lab_result_value_matches_status
            resulted_at=NULL                                       | ck_lab_result_resulted_at_matches_status
            status='PENDING'; value_numeric=NULL; result_unit=NULL | ck_lab_result_resulted_at_matches_status
            collected_at='-infinity'                               | ck_lab_result_collected_at_finite
            resulted_at='infinity'                                 | ck_lab_result_resulted_at_finite
            resulted_at='2026-05-11 09:14Z'                        | ck_lab_result_period
            value_numeric=NULL; result_unit=NULL; value_text=' '   | ck_lab_result_value_text_not_blank
            result_unit=''                                         | ck_lab_result_unit_not_blank
            result_unit=NULL                                       | ck_lab_result_unit_matches_value
            value_numeric=NULL; value_text='Negative'              | ck_lab_result_unit_matches_value
            value_numeric='NaN'                                    | ck_lab_result_value_numeric_finite
            value_numeric='Infinity'                               | ck_lab_result_value_numeric_finite
            value_numeric='-Infinity'                              | ck_lab_result_value_numeric_finite
            reference_low='-Infinity'                              | ck_lab_result_reference_low_finite
            reference_high='NaN'                                   | ck_lab_result_reference_high_finite
            value_numeric=NULL; result_unit=NULL; value_text='Negative'; reference_low=1 | ck_lab_result_reference_needs_numeric
            reference_low=6; reference_high=4                      | ck_lab_result_reference_order
            abnormal_flag='CRITICAL'                               | ck_lab_result_flag
            status='PENDING'; value_numeric=NULL; result_unit=NULL; resulted_at=NULL; abnormal_flag='N' | ck_lab_result_flag_needs_result
            value_numeric=NULL; result_unit=NULL; value_text='Positive'; abnormal_flag='H'  | ck_lab_result_flag_needs_numeric
            value_numeric=NULL; result_unit=NULL; value_text='Positive'; abnormal_flag='LL' | ck_lab_result_flag_needs_numeric
            abnormal_flag='A'                                      | ck_lab_result_flag_needs_text
            """)
    void rejectsInvalidLabResult(String change, String constraint) {
        assertViolation(() -> labResult(encounterId, labTestId).change(change).insert(loader),
                CHECK_VIOLATION, constraint);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            abnormal_flag=NULL
            status='CORRECTED'; abnormal_flag='HH'; reference_low=4; reference_high=5.6
            abnormal_flag='L'; reference_low=9
            abnormal_flag='N'; reference_high=9
            reference_low=5; reference_high=5
            resulted_at='2026-05-11 09:15Z'
            value_numeric=-1.5
            value_numeric=NULL; result_unit=NULL; value_text='Positive'; abnormal_flag='A'
            value_numeric=NULL; result_unit=NULL; value_text='Negative'; abnormal_flag='N'
            status='PENDING'; value_numeric=NULL; result_unit=NULL; resulted_at=NULL
            status='CANCELLED'; value_numeric=NULL; result_unit=NULL; resulted_at=NULL
            """)
    void acceptsValidLabResult(String change) {
        assertThatCode(() -> labResult(encounterId, labTestId).change(change).insert(loader))
                .doesNotThrowAnyException();
    }

    @Test
    void allowsRepeatedLabResultsAndMedicationOrders() {
        assertThatCode(() -> {
            labResult(encounterId, labTestId).insert(loader);
            labResult(encounterId, labTestId).insert(loader);
            medication(encounterId, drugId).insert(loader);
            medication(encounterId, drugId).insert(loader);
        }).doesNotThrowAnyException();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            dose_amount=0            | ck_medication_dose_amount
            dose_amount=-1           | ck_medication_dose_amount
            dose_amount='NaN'        | ck_medication_dose_amount
            dose_amount='Infinity'   | ck_medication_dose_amount
            dose_amount='-Infinity'  | ck_medication_dose_amount
            dose_unit=''             | ck_medication_dose_unit_not_blank
            route=' '                | ck_medication_route_not_blank
            frequency=''             | ck_medication_frequency_not_blank
            status='PAUSED'; end_date='2026-05-12' | ck_medication_status
            ordered_at='infinity'    | ck_medication_ordered_at_finite
            start_date='-infinity'   | ck_medication_start_date_finite
            end_date='infinity'      | ck_medication_end_date_finite
            end_date='2026-05-10'    | ck_medication_period
            status='COMPLETED'       | ck_medication_end_date_required
            status='STOPPED'         | ck_medication_end_date_required
            """)
    void rejectsInvalidMedication(String change, String constraint) {
        assertViolation(() -> medication(encounterId, drugId).change(change).insert(loader),
                CHECK_VIOLATION, constraint);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            dose_amount=0.001
            end_date='2999-01-01'
            status='COMPLETED'; end_date='2026-05-11'
            status='STOPPED'; end_date='2026-06-01'
            """)
    void acceptsValidMedication(String change) {
        assertThatCode(() -> medication(encounterId, drugId).change(change).insert(loader))
                .doesNotThrowAnyException();
    }
}
