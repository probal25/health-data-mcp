package ws.probal.healthdata.application.access;

import java.util.List;
import java.util.Objects;

import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.InvalidRequestException;

/** The one gate in front of patient data. Every use case passes it before reading. */
@Component
public class PatientAccess {

    private final AccessPolicy policy;
    private final PatientRepository patients;

    public PatientAccess(AccessPolicy policy, PatientRepository patients) {
        this.policy = policy;
        this.patients = patients;
    }

    public Patient require(Caller caller, long patientId) {
        Objects.requireNonNull(caller, "caller");
        if (patientId < 1) {
            throw new InvalidRequestException("patientId must be positive");
        }
        // The policy is asked first, so a refused caller causes no patient lookup.
        if (!policy.mayReadPatient(caller, patientId)) {
            throw new PatientNotAccessibleException();
        }
        return patients.findById(patientId).orElseThrow(PatientNotAccessibleException::new);
    }

    /** The patients among those found that the caller may read, in the same order. */
    public List<Patient> readable(Caller caller, List<Patient> found) {
        Objects.requireNonNull(caller, "caller");
        return found.stream()
                .filter(patient -> policy.mayReadPatient(caller, patient.patientId()))
                .toList();
    }
}
