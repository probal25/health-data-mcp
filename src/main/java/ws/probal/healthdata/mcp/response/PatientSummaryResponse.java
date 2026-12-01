package ws.probal.healthdata.mcp.response;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import ws.probal.healthdata.application.result.PatientSummary;

/**
 * Response of {@code get_patient_summary}. Each list is newest first, and the matching
 * {@code more...} component says that records exist beyond those listed.
 *
 * @param age              completed years today (UTC)
 * @param currentAdmission left out when the patient is not admitted
 * @param notices          the caveats that apply to the sections
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PatientSummaryResponse(
        PatientInfo patient,
        int age,
        @Nullable AdmissionEntry currentAdmission,
        List<EncounterEntry> recentEncounters,
        boolean moreEncounters,
        List<DiagnosisEntry> recentDiagnoses,
        boolean moreDiagnoses,
        List<LabResultEntry> recentLabResults,
        boolean moreLabResults,
        List<MedicationOrderEntry> activeMedicationOrders,
        boolean moreActiveMedicationOrders,
        List<String> notices) {

    private static final List<String> NOTICES = List.of(DiagnosisHistoryResponse.NOTICE,
            LabResultsResponse.NOTICE, MedicationHistoryResponse.NOTICE);

    public static PatientSummaryResponse from(PatientSummary summary) {
        return new PatientSummaryResponse(
                PatientInfo.from(summary.patient()),
                summary.age(),
                summary.currentAdmission().map(AdmissionEntry::from).orElse(null),
                summary.recentEncounters().items().stream().map(EncounterEntry::from).toList(),
                summary.recentEncounters().truncated(),
                summary.recentDiagnoses().items().stream().map(DiagnosisEntry::from).toList(),
                summary.recentDiagnoses().truncated(),
                summary.recentLabResults().items().stream().map(LabResultEntry::from).toList(),
                summary.recentLabResults().truncated(),
                summary.activeMedicationOrders().items().stream()
                        .map(MedicationOrderEntry::from).toList(),
                summary.activeMedicationOrders().truncated(),
                NOTICES);
    }
}
