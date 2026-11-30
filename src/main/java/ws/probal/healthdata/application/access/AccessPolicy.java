package ws.probal.healthdata.application.access;

/** Decides whether a caller may read a patient's data. */
public interface AccessPolicy {

    boolean mayReadPatient(Caller caller, long patientId);
}
