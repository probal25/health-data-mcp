package ws.probal.healthdata.application.repository;

import java.util.Optional;

import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Reads a patient's inpatient stays. */
public interface AdmissionRepository {

    /** Stays overlapping the range, newest first by admission time. */
    Bounded<AdmissionRecord> findByPatient(long patientId, DateRange range, ResultLimit limit);

    /** The stay without a discharge, if any. The schema allows at most one per patient. */
    Optional<AdmissionRecord> findOngoing(long patientId);
}
