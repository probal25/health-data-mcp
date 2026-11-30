package ws.probal.healthdata.application.repository;

import ws.probal.healthdata.domain.encounter.EncounterRecord;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Reads a patient's encounters. */
public interface EncounterRepository {

    /** Newest first by start time. */
    Bounded<EncounterRecord> findByPatient(long patientId, ResultLimit limit);
}
