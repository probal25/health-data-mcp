package ws.probal.healthdata.mcp.response;

import java.util.List;

import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.query.Bounded;

/**
 * Response of {@code get_diagnosis_history}.
 *
 * @param truncated more diagnoses exist than are listed
 */
public record DiagnosisHistoryResponse(
        long patientId,
        List<DiagnosisEntry> diagnoses,
        boolean truncated,
        String notice) {

    public static final String NOTICE = "This is diagnosis history, not a list of current "
            + "conditions. One condition may appear once for each encounter.";

    public static DiagnosisHistoryResponse from(long patientId,
            Bounded<DiagnosisRecord> diagnoses) {
        return new DiagnosisHistoryResponse(patientId,
                diagnoses.items().stream().map(DiagnosisEntry::from).toList(),
                diagnoses.truncated(), NOTICE);
    }
}
