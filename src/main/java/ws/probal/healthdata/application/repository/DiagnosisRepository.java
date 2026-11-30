package ws.probal.healthdata.application.repository;

import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Reads a patient's recorded diagnoses. */
public interface DiagnosisRepository {

    /** Newest first by recorded time. */
    Bounded<DiagnosisRecord> findByPatient(long patientId, ResultLimit limit);
}
