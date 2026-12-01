package ws.probal.healthdata.application.repository;

/** Reads which callers are assigned to which patients. */
public interface AssignmentRepository {

    boolean isAssigned(String callerId, long patientId);
}
