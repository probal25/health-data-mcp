package ws.probal.healthdata.domain.patient;

import java.time.LocalDate;
import java.time.Period;

/** A person receiving care. */
public record Patient(
        long patientId,
        String mrn,
        String givenName,
        String familyName,
        LocalDate dateOfBirth,
        SexAtBirth sexAtBirth) {

    /** Completed years on the given date. A 29 February birthday counts from 1 March in other years. */
    public int ageOn(LocalDate date) {
        if (date.isBefore(dateOfBirth)) {
            throw new IllegalArgumentException("date is before the date of birth");
        }
        return Period.between(dateOfBirth, date).getYears();
    }
}
