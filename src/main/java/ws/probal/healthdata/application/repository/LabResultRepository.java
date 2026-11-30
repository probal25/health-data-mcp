package ws.probal.healthdata.application.repository;

import java.util.Optional;

import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Reads lab tests and a patient's results. */
public interface LabResultRepository {

    Optional<LabTest> findTest(String loincCode);

    /** Results for every test, newest first by collection time. */
    Bounded<LabResult> findByPatient(long patientId, ResultLimit limit);

    /** Results for one test, newest first by collection time. */
    Bounded<LabResult> findByPatientAndTest(long patientId, String loincCode, ResultLimit limit);
}
