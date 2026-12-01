package ws.probal.healthdata.mcp.response;

import java.util.List;

import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.Bounded;

/**
 * Response of {@code search_patients}.
 *
 * @param truncated more patients match than are listed
 */
public record PatientSearchResponse(List<PatientInfo> patients, boolean truncated) {

    public static PatientSearchResponse from(Bounded<Patient> matches) {
        return new PatientSearchResponse(
                matches.items().stream().map(PatientInfo::from).toList(),
                matches.truncated());
    }
}
