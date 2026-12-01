package ws.probal.healthdata.mcp.response;

import java.time.LocalDate;

import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.patient.SexAtBirth;

/** Who a patient is. */
public record PatientInfo(
        long patientId,
        String mrn,
        String givenName,
        String familyName,
        LocalDate dateOfBirth,
        SexAtBirth sexAtBirth) {

    public static PatientInfo from(Patient patient) {
        return new PatientInfo(patient.patientId(), patient.mrn(), patient.givenName(),
                patient.familyName(), patient.dateOfBirth(), patient.sexAtBirth());
    }
}
