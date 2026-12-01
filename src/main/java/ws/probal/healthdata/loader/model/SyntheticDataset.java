package ws.probal.healthdata.loader.model;

import java.util.List;

import ws.probal.healthdata.loader.catalog.CatalogDiagnosisCode;
import ws.probal.healthdata.loader.catalog.CatalogDrug;
import ws.probal.healthdata.loader.catalog.CatalogLabTest;

/** Everything one load writes: reference data, patients with their records and access. */
public record SyntheticDataset(
        List<CatalogDiagnosisCode> diagnosisCodes,
        List<CatalogLabTest> labTests,
        List<CatalogDrug> drugs,
        List<SyntheticPatient> patients,
        List<SyntheticAssignment> assignments) {

    public SyntheticDataset {
        diagnosisCodes = List.copyOf(diagnosisCodes);
        labTests = List.copyOf(labTests);
        drugs = List.copyOf(drugs);
        patients = List.copyOf(patients);
        assignments = List.copyOf(assignments);
    }
}
