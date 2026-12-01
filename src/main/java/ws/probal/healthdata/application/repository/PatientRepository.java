package ws.probal.healthdata.application.repository;

import java.time.LocalDate;
import java.util.Optional;

import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Reads patients. */
public interface PatientRepository {

    Optional<Patient> findById(long patientId);

    Optional<Patient> findByMrn(String mrn);

    /** Exact matches, ignoring the case of the family name, ordered by given name. */
    Bounded<Patient> findByFamilyNameAndBirthDate(String familyName, LocalDate dateOfBirth,
            ResultLimit limit);
}
