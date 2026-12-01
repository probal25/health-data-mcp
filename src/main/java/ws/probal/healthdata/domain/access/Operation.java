package ws.probal.healthdata.domain.access;

/** What a caller asked to do with patient data. Stored in the audit log by name. */
public enum Operation {
    SEARCH_PATIENTS,
    PATIENT_SUMMARY,
    ADMISSION_HISTORY,
    DIAGNOSIS_HISTORY,
    LAB_RESULTS,
    MEDICATION_HISTORY
}
