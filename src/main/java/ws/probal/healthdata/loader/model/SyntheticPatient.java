package ws.probal.healthdata.loader.model;

import java.time.LocalDate;
import java.util.List;

import ws.probal.healthdata.domain.patient.SexAtBirth;

/** An invented person and their encounters. */
public record SyntheticPatient(
        String mrn,
        String givenName,
        String familyName,
        LocalDate dateOfBirth,
        SexAtBirth sexAtBirth,
        List<SyntheticEncounter> encounters) {

    public SyntheticPatient {
        encounters = List.copyOf(encounters);
    }
}
