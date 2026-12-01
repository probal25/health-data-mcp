package ws.probal.healthdata.application.access;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;

import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.repository.AccessAuditRepository;
import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.domain.access.AccessEvent;
import ws.probal.healthdata.domain.access.AccessOutcome;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.access.ReadScope;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.InvalidRequestException;

/**
 * The one gate in front of patient data. Every use case passes it before reading, and every
 * decision is recorded before data is returned. When recording fails, the request fails.
 */
@Component
public class PatientAccess {

    private final AccessPolicy policy;
    private final PatientRepository patients;
    private final AccessAuditRepository audit;

    public PatientAccess(AccessPolicy policy, PatientRepository patients,
            AccessAuditRepository audit) {
        this.policy = policy;
        this.patients = patients;
        this.audit = audit;
    }

    public Patient require(Caller caller, Operation operation, long patientId) {
        Objects.requireNonNull(caller, "caller");
        Objects.requireNonNull(operation, "operation");
        if (patientId < 1) {
            throw new InvalidRequestException("patientId must be positive");
        }
        // The policy is asked first, so a refused caller causes no patient lookup.
        if (!policy.mayReadPatient(caller, patientId)) {
            record(caller, operation, patientId, AccessOutcome.DENIED);
            throw new PatientNotAccessibleException();
        }
        Optional<Patient> patient = patients.findById(patientId);
        record(caller, operation, patientId,
                patient.isPresent() ? AccessOutcome.ALLOWED : AccessOutcome.NOT_FOUND);
        return patient.orElseThrow(PatientNotAccessibleException::new);
    }

    /** The patients a search of this caller may look at. */
    public ReadScope searchScope(Caller caller) {
        Objects.requireNonNull(caller, "caller");
        return policy.searchScope(caller);
    }

    /** Records which patients a search is about to show, or that it shows nobody. */
    public void recordSearch(Caller caller, List<Patient> shown) {
        Objects.requireNonNull(caller, "caller");
        if (shown.isEmpty()) {
            audit.record(List.of(event(caller, Operation.SEARCH_PATIENTS, OptionalLong.empty(),
                    AccessOutcome.NO_MATCH)));
            return;
        }
        audit.record(shown.stream()
                .map(patient -> event(caller, Operation.SEARCH_PATIENTS,
                        OptionalLong.of(patient.patientId()), AccessOutcome.ALLOWED))
                .toList());
    }

    private void record(Caller caller, Operation operation, long patientId,
            AccessOutcome outcome) {
        audit.record(List.of(event(caller, operation, OptionalLong.of(patientId), outcome)));
    }

    private static AccessEvent event(Caller caller, Operation operation, OptionalLong patientId,
            AccessOutcome outcome) {
        return new AccessEvent(caller.id(), operation, patientId, outcome, caller.requestId());
    }
}
