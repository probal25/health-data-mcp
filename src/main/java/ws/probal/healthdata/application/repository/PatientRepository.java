package ws.probal.healthdata.application.repository;

import java.util.Optional;

import ws.probal.healthdata.domain.patient.Patient;

/** Reads patients. */
public interface PatientRepository {

    Optional<Patient> findById(long patientId);
}
