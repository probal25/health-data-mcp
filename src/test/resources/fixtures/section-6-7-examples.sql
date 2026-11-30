-- The synthetic examples of architecture section 6.7. All people and events are invented.
-- Sent as one multi-statement query, so it loads in a single transaction. Times are UTC.

INSERT INTO patient (patient_id, mrn, given_name, family_name, date_of_birth, sex_at_birth)
OVERRIDING SYSTEM VALUE VALUES
    (1, 'SYN-000001', 'Asha', 'Testpatient', '1968-03-14', 'FEMALE'),
    (2, 'SYN-000002', 'Ravi', 'Sampleson', '1951-09-02', 'MALE');

INSERT INTO encounter (encounter_id, patient_id, encounter_class, started_at, ended_at, reason)
OVERRIDING SYSTEM VALUE VALUES
    (100, 1, 'OUTPATIENT', '2026-05-11 09:00Z', '2026-05-11 09:30Z', 'Diabetes review'),
    (101, 1, 'OUTPATIENT', '2026-10-12 09:00Z', '2026-10-12 09:25Z', 'Follow-up'),
    (102, 2, 'INPATIENT', '2026-11-28 14:10Z', NULL, 'Fever and cough');

INSERT INTO admission (encounter_id, admission_type, admission_source, ward, admitted_at)
VALUES (102, 'EMERGENCY', 'EMERGENCY_DEPT', 'Medical Ward A', '2026-11-28 17:30Z');

INSERT INTO diagnosis_code (diagnosis_code, description) VALUES
    ('E11.9', 'Type 2 diabetes mellitus without complications'),
    ('I10', 'Essential (primary) hypertension'),
    ('J18.9', 'Pneumonia, unspecified organism'),
    ('E87.6', 'Hypokalemia');

INSERT INTO diagnosis (diagnosis_id, encounter_id, diagnosis_code, diagnosis_role, recorded_at)
OVERRIDING SYSTEM VALUE VALUES
    (1, 100, 'E11.9', 'PRIMARY', '2026-05-11 09:20Z'),
    (2, 101, 'E11.9', 'PRIMARY', '2026-10-12 09:15Z'),
    (3, 101, 'I10', 'SECONDARY', '2026-10-12 09:15Z'),
    (4, 102, 'J18.9', 'PRIMARY', '2026-11-28 17:30Z'),
    (5, 102, 'E87.6', 'SECONDARY', '2026-11-28 17:30Z');

INSERT INTO lab_test (lab_test_id, loinc_code, test_name, default_unit)
OVERRIDING SYSTEM VALUE VALUES
    (1, '4548-4', 'Hemoglobin A1c', '%'),
    (2, '6690-2', 'White blood cell count', '10*3/uL'),
    (3, '2823-3', 'Potassium, serum or plasma', 'mmol/L'),
    (4, '5804-0', 'Protein, urine test strip', 'mg/dL');

INSERT INTO lab_result (lab_result_id, encounter_id, lab_test_id, status, value_numeric, value_text,
                        result_unit, reference_low, reference_high, abnormal_flag,
                        collected_at, resulted_at)
OVERRIDING SYSTEM VALUE VALUES
    (1, 100, 1, 'FINAL', 8.4, NULL, '%', 4.0, 5.6, 'H', '2026-05-11 09:15Z', '2026-05-11 13:00Z'),
    (2, 101, 1, 'FINAL', 7.8, NULL, '%', 4.0, 5.6, 'H', '2026-10-12 09:10Z', '2026-10-12 12:40Z'),
    (3, 101, 4, 'FINAL', NULL, 'Negative', NULL, NULL, NULL, 'N', '2026-10-12 09:10Z', '2026-10-12 10:05Z'),
    (4, 102, 2, 'FINAL', 15.2, NULL, '10*3/uL', 4.0, 11.0, 'H', '2026-11-28 14:40Z', '2026-11-28 15:20Z'),
    (5, 102, 3, 'FINAL', 3.1, NULL, 'mmol/L', 3.5, 5.1, 'L', '2026-11-28 14:40Z', '2026-11-28 15:25Z'),
    (6, 102, 3, 'PENDING', NULL, NULL, NULL, NULL, NULL, NULL, '2026-11-30 06:00Z', NULL);

INSERT INTO drug (drug_id, generic_name, strength, dosage_form)
OVERRIDING SYSTEM VALUE VALUES
    (1, 'Metformin', '500 mg', 'Oral tablet'),
    (2, 'Lisinopril', '10 mg', 'Oral tablet'),
    (3, 'Ceftriaxone', '1 g', 'Powder for injection'),
    (4, 'Potassium chloride', '20 mEq', 'Extended-release oral tablet');

INSERT INTO medication (medication_id, encounter_id, drug_id, dose_amount, dose_unit, route,
                        frequency, status, ordered_at, start_date, end_date)
OVERRIDING SYSTEM VALUE VALUES
    (1, 100, 1, 500, 'mg', 'ORAL', 'BID', 'ACTIVE', '2026-05-11 09:25Z', '2026-05-11', NULL),
    (2, 101, 2, 10, 'mg', 'ORAL', 'DAILY', 'ACTIVE', '2026-10-12 09:20Z', '2026-10-12', NULL),
    (3, 102, 3, 1, 'g', 'IV', 'DAILY', 'ACTIVE', '2026-11-28 17:45Z', '2026-11-28', NULL),
    (4, 102, 4, 20, 'mEq', 'ORAL', 'BID', 'COMPLETED', '2026-11-28 17:45Z', '2026-11-28', '2026-11-29');
