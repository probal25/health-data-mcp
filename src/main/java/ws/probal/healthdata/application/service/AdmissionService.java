package ws.probal.healthdata.application.service;

import org.springframework.stereotype.Service;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.repository.AdmissionRepository;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Use case: a patient's admission history. */
@Service
public class AdmissionService {

    private final PatientAccess access;
    private final AdmissionRepository admissions;

    AdmissionService(PatientAccess access, AdmissionRepository admissions) {
        this.access = access;
        this.admissions = admissions;
    }

    /** Inpatient stays that overlap the range, including ongoing ones. */
    public Bounded<AdmissionRecord> history(Caller caller, long patientId, DateRange range,
            ResultLimit limit) {
        access.require(caller, Operation.ADMISSION_HISTORY, patientId);
        return admissions.findByPatient(patientId, range, limit);
    }
}
