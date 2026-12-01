package ws.probal.healthdata.application.access;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.repository.AssignmentRepository;
import ws.probal.healthdata.domain.access.ReadScope;

/** A caller may read only the patients assigned to them. Used in the {@code http} profile. */
@Component
@Profile("http")
class AssignedPatientPolicy implements AccessPolicy {

    private final AssignmentRepository assignments;

    AssignedPatientPolicy(AssignmentRepository assignments) {
        this.assignments = assignments;
    }

    @Override
    public boolean mayReadPatient(Caller caller, long patientId) {
        return assignments.isAssigned(caller.id(), patientId);
    }

    @Override
    public ReadScope searchScope(Caller caller) {
        return new ReadScope.AssignedTo(caller.id());
    }
}
