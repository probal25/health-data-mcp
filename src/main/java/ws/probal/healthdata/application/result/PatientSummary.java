package ws.probal.healthdata.application.result;

import java.util.Optional;

import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.encounter.EncounterRecord;
import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.Bounded;

/**
 * A short picture of one patient. Each list is newest first and says when more exists.
 *
 * @param age completed years today (UTC); there is no date of death to stop at
 */
public record PatientSummary(
        Patient patient,
        int age,
        Optional<AdmissionRecord> currentAdmission,
        Bounded<EncounterRecord> recentEncounters,
        Bounded<DiagnosisRecord> recentDiagnoses,
        Bounded<LabResult> recentLabResults,
        Bounded<MedicationOrder> activeMedicationOrders) {
}
