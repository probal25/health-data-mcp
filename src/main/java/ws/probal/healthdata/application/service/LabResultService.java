package ws.probal.healthdata.application.service;

import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.stereotype.Service;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.repository.LabResultRepository;
import ws.probal.healthdata.application.result.LabHistory;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.query.InvalidRequestException;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Use case: a patient's lab results. */
@Service
public class LabResultService {

    /** The shape of a LOINC code. The check digit is not verified. */
    private static final Pattern LOINC_CODE = Pattern.compile("[0-9]{1,7}-[0-9]");

    private final PatientAccess access;
    private final LabResultRepository labResults;

    LabResultService(PatientAccess access, LabResultRepository labResults) {
        this.access = access;
        this.labResults = labResults;
    }

    /**
     * Results by collection time, including pending and cancelled ones.
     *
     * @param loincCode the test to show, or empty for every test
     */
    public LabHistory history(Caller caller, long patientId, Optional<String> loincCode,
            ResultLimit limit) {
        // The rejected text is not repeated in the message.
        if (loincCode.isPresent() && !LOINC_CODE.matcher(loincCode.get()).matches()) {
            throw new InvalidRequestException("testType must be a LOINC code such as 4548-4");
        }
        access.require(caller, Operation.LAB_RESULTS, patientId);
        if (loincCode.isEmpty()) {
            return new LabHistory(Optional.empty(), labResults.findByPatient(patientId, limit));
        }
        String code = loincCode.get();
        LabTest test = labResults.findTest(code)
                .orElseThrow(() -> new UnknownLabTestException(code));
        return new LabHistory(Optional.of(test),
                labResults.findByPatientAndTest(patientId, code, limit));
    }
}
