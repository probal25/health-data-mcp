package ws.probal.healthdata.application.service;

import org.springframework.stereotype.Service;

import ws.probal.healthdata.application.repository.LabResultRepository;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Use case: which lab tests are there? Reads no patient data, so it checks no access. */
@Service
public class LabTestCatalogService {

    private final LabResultRepository labResults;

    LabTestCatalogService(LabResultRepository labResults) {
        this.labResults = labResults;
    }

    /** The catalog by name, up to the largest list allowed. */
    public Bounded<LabTest> list() {
        return labResults.findTests(new ResultLimit(ResultLimit.MAXIMUM));
    }
}
