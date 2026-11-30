package ws.probal.healthdata.loader;

/**
 * The rules the database does not enforce (architecture sections 5.3, 6.3 and 9), for data
 * "as of" 2026-11-30 12:00 UTC. Each has a query for the rows that break it and a statement
 * that plants such a row. The limits and name list are written out again here on purpose, so
 * that a mistake in the loader is not repeated by its check.
 *
 * <p>Textual results need no flag rule: the database already allows them only {@code N},
 * {@code A} or none.
 */
enum DataRule {

    NOTHING_BEFORE_BIRTH("""
            SELECT 1 FROM encounter e JOIN patient p USING (patient_id)
             WHERE (e.started_at AT TIME ZONE 'UTC')::date < p.date_of_birth
            """, """
            UPDATE patient SET date_of_birth = '2026-11-01' WHERE mrn = 'SYN-000001'
            """),

    NOTHING_AFTER_THE_AS_OF_TIME("""
            SELECT 1 FROM (
                SELECT greatest(started_at, ended_at) AS happened FROM encounter
                UNION ALL SELECT greatest(admitted_at, discharged_at) FROM admission
                UNION ALL SELECT recorded_at FROM diagnosis
                UNION ALL SELECT greatest(collected_at, resulted_at) FROM lab_result
                UNION ALL SELECT greatest(ordered_at,
                          start_date::timestamp AT TIME ZONE 'UTC') FROM medication
            ) events
             WHERE happened > TIMESTAMPTZ '2026-11-30 12:00Z'
            """, """
            UPDATE diagnosis SET recorded_at = '2027-01-01 00:00Z'
             WHERE diagnosis_id = (SELECT min(diagnosis_id) FROM diagnosis)
            """),

    COLLECTED_DURING_THE_ENCOUNTER("""
            SELECT 1 FROM lab_result r JOIN encounter e USING (encounter_id)
             WHERE r.collected_at < e.started_at OR r.collected_at > e.ended_at
            """, """
            UPDATE lab_result SET collected_at = collected_at - INTERVAL '1 day'
             WHERE lab_result_id = (SELECT min(lab_result_id) FROM lab_result)
            """),

    DIAGNOSED_DURING_THE_ENCOUNTER("""
            SELECT 1 FROM diagnosis d JOIN encounter e USING (encounter_id)
             WHERE d.recorded_at < e.started_at OR d.recorded_at > e.ended_at
            """, """
            UPDATE diagnosis SET recorded_at = recorded_at - INTERVAL '1 day'
             WHERE diagnosis_id = (SELECT min(diagnosis_id) FROM diagnosis)
            """),

    ORDERED_DURING_THE_ENCOUNTER("""
            SELECT 1 FROM medication m JOIN encounter e USING (encounter_id)
             WHERE m.ordered_at < e.started_at OR m.ordered_at > e.ended_at
            """, """
            UPDATE medication SET ordered_at = ordered_at - INTERVAL '1 day'
             WHERE medication_id = (SELECT min(medication_id) FROM medication)
            """),

    NUMERIC_FLAG_AGREES_WITH_THE_LIMITS("""
            SELECT 1
              FROM lab_result r
              JOIN lab_test t USING (lab_test_id)
              LEFT JOIN (VALUES ('6690-2', 2.0, 30.0), ('2823-3', 2.5, 6.5),
                                ('2951-2', 120, 160), ('2345-7', 40, 500),
                                ('2160-0', NULL, 7.4), ('718-7', 7.0, 20.0),
                                ('777-3', 20, 1000))
                        AS critical (loinc_code, low, high) USING (loinc_code)
             WHERE r.value_numeric IS NOT NULL
               AND r.abnormal_flag <> CASE
                       WHEN num_nonnulls(r.reference_low, r.reference_high) = 0 THEN ''
                       WHEN r.value_numeric < critical.low THEN 'LL'
                       WHEN r.value_numeric > critical.high THEN 'HH'
                       WHEN r.value_numeric < r.reference_low THEN 'L'
                       WHEN r.value_numeric > r.reference_high THEN 'H'
                       ELSE 'N'
                   END
            """, """
            UPDATE lab_result SET abnormal_flag = 'N'
             WHERE lab_result_id = (SELECT min(lab_result_id) FROM lab_result
                                     WHERE abnormal_flag = 'H')
            """),

    NO_ACTIVE_ORDER_PAST_ITS_END("""
            SELECT 1 FROM medication
             WHERE status = 'ACTIVE' AND end_date < DATE '2026-11-30'
            """, """
            UPDATE medication SET end_date = start_date
             WHERE medication_id = (SELECT min(medication_id) FROM medication
                                     WHERE status = 'ACTIVE' AND start_date < '2026-11-30')
            """),

    PLANNED_END_OF_AN_ACTIVE_ORDER_IS_A_YEAR_AWAY("""
            SELECT 1 FROM medication
             WHERE status = 'ACTIVE' AND end_date < DATE '2027-11-30'
            """, """
            UPDATE medication SET end_date = '2027-03-01'
             WHERE medication_id = (SELECT min(medication_id) FROM medication
                                     WHERE status = 'ACTIVE')
            """),

    NO_ORDER_STARTS_BEFORE_IT_WAS_PLACED("""
            SELECT 1 FROM medication
             WHERE start_date < (ordered_at AT TIME ZONE 'UTC')::date
            """, """
            UPDATE medication SET start_date = start_date - 1
             WHERE medication_id = (SELECT min(medication_id) FROM medication)
            """),

    ORDER_VALUES_ARE_CONTROLLED("""
            SELECT 1 FROM medication
             WHERE dose_unit NOT IN ('mg', 'g', 'mcg', 'mEq', 'units')
                OR route NOT IN ('ORAL', 'IV', 'SUBCUTANEOUS', 'INHALED')
                OR frequency NOT IN ('DAILY', 'BID', 'TID', 'AS_NEEDED')
            """, """
            UPDATE medication SET route = 'by mouth'
             WHERE medication_id = (SELECT min(medication_id) FROM medication)
            """),

    NO_ENCOUNTER_AFTER_DEATH("""
            SELECT 1
              FROM admission a
              JOIN encounter last_stay USING (encounter_id)
              JOIN encounter later ON later.patient_id = last_stay.patient_id
               AND later.started_at >= a.discharged_at
             WHERE a.discharge_disposition = 'DECEASED'
            """, """
            INSERT INTO encounter (patient_id, encounter_class, started_at)
            SELECT patient_id, 'OUTPATIENT', '2026-10-01 09:00Z'
              FROM patient WHERE mrn = 'SYN-000008'
            """),

    NO_ACTIVE_ORDER_AFTER_DEATH("""
            SELECT 1
              FROM admission a
              JOIN encounter last_stay USING (encounter_id)
              JOIN encounter any_stay ON any_stay.patient_id = last_stay.patient_id
              JOIN medication m ON m.encounter_id = any_stay.encounter_id
             WHERE a.discharge_disposition = 'DECEASED' AND m.status = 'ACTIVE'
            """, """
            UPDATE medication SET status = 'ACTIVE'
             WHERE encounter_id IN (SELECT encounter_id FROM admission
                                     WHERE discharge_disposition = 'DECEASED')
            """),

    NOTHING_BEGINS_DURING_AN_INPATIENT_STAY("""
            SELECT 1
              FROM encounter stay
              JOIN encounter other ON other.patient_id = stay.patient_id
               AND other.encounter_id <> stay.encounter_id
             WHERE stay.encounter_class = 'INPATIENT'
               AND other.started_at >= stay.started_at
               AND other.started_at < coalesce(stay.ended_at, 'infinity')
            """, """
            INSERT INTO encounter (patient_id, encounter_class, started_at, ended_at)
            SELECT patient_id, 'OUTPATIENT', '2026-11-29 10:00Z', '2026-11-29 10:30Z'
              FROM patient WHERE mrn = 'SYN-000002'
            """),

    FAMILY_NAMES_ARE_OBVIOUSLY_FAKE("""
            SELECT 1 FROM patient
             WHERE family_name NOT IN ('Testpatient', 'Sampleson', 'Mockwell', 'Fakeman',
                    'Exampleton', 'Placeholder', 'Synthetica', 'Demoworth', 'Dummyfield',
                    'Pretendson', 'Specimen', 'Fictional', 'Notreal', 'Invented', 'Madeup')
            """, """
            UPDATE patient SET family_name = 'Smith' WHERE mrn = 'SYN-000003'
            """);

    private final String offendingRows;
    private final String plantedViolation;

    DataRule(String offendingRows, String plantedViolation) {
        this.offendingRows = offendingRows;
        this.plantedViolation = plantedViolation;
    }

    String offendingRows() {
        return offendingRows;
    }

    String plantedViolation() {
        return plantedViolation;
    }
}
