package ws.probal.healthdata.application.service;

import org.springframework.stereotype.Service;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.repository.DiagnosisRepository;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Use case: a patient's diagnosis history. */
@Service
public class DiagnosisService {

    private final PatientAccess access;
    private final DiagnosisRepository diagnoses;

    DiagnosisService(PatientAccess access, DiagnosisRepository diagnoses) {
        this.access = access;
        this.diagnoses = diagnoses;
    }

    /** Every recorded diagnosis, so one condition may appear once per encounter. */
    public Bounded<DiagnosisRecord> history(Caller caller, long patientId, ResultLimit limit) {
        access.require(caller, Operation.DIAGNOSIS_HISTORY, patientId);
        return diagnoses.findByPatient(patientId, limit);
    }
}
