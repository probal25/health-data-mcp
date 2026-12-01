package ws.probal.healthdata.application.access;

import ws.probal.healthdata.domain.access.ReadScope;

/** Decides which patients a caller may read. Both answers must agree with each other. */
public interface AccessPolicy {

    boolean mayReadPatient(Caller caller, long patientId);

    /** The patients a search of this caller may look at. */
    ReadScope searchScope(Caller caller);
}
