package ws.probal.healthdata.application.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;

import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.repository.AdmissionRepository;
import ws.probal.healthdata.application.repository.DiagnosisRepository;
import ws.probal.healthdata.application.repository.EncounterRepository;
import ws.probal.healthdata.application.repository.LabResultRepository;
import ws.probal.healthdata.application.repository.MedicationOrderRepository;
import ws.probal.healthdata.application.result.PatientSummary;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Use case: a short summary of one patient. */
@Service
public class PatientSummaryService {

    /** Kept small: this is the largest disclosure of any single call. */
    static final ResultLimit SECTION_LIMIT = new ResultLimit(5);

    private final PatientAccess access;
    private final EncounterRepository encounters;
    private final AdmissionRepository admissions;
    private final DiagnosisRepository diagnoses;
    private final LabResultRepository labResults;
    private final MedicationOrderRepository orders;
    private final Clock clock;
    private final TransactionTemplate snapshot;

    PatientSummaryService(PatientAccess access, EncounterRepository encounters,
            AdmissionRepository admissions, DiagnosisRepository diagnoses,
            LabResultRepository labResults, MedicationOrderRepository orders, Clock clock,
            PlatformTransactionManager transactions) {
        this.access = access;
        this.encounters = encounters;
        this.admissions = admissions;
        this.diagnoses = diagnoses;
        this.labResults = labResults;
        this.orders = orders;
        this.clock = clock;
        this.snapshot = new TransactionTemplate(transactions);
        this.snapshot.setReadOnly(true);
        this.snapshot.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    /** The clinical sections come from one database snapshot, so they cannot contradict. */
    public PatientSummary summarise(Caller caller, long patientId) {
        // Outside the snapshot: the audit entry needs a transaction of its own, and opening
        // it while holding a connection could exhaust the connection pool.
        Patient patient = access.require(caller, Operation.PATIENT_SUMMARY, patientId);
        return snapshot.execute(status -> new PatientSummary(
                patient,
                patient.ageOn(LocalDate.ofInstant(clock.instant(), ZoneOffset.UTC)),
                admissions.findOngoing(patientId),
                encounters.findByPatient(patientId, SECTION_LIMIT),
                diagnoses.findByPatient(patientId, SECTION_LIMIT),
                labResults.findByPatient(patientId, SECTION_LIMIT),
                orders.findActiveByPatient(patientId, SECTION_LIMIT)));
    }
}
