package ws.probal.healthdata.loader.generator;

import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.ALBUTEROL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.ALT;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.AMLODIPINE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.CHOLESTEROL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.CREATININE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.C_REACTIVE_PROTEIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.GLUCOSE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.HBA1C;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.HDL_CHOLESTEROL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.HEMOGLOBIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.IBUPROFEN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.INSULIN_GLARGINE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.LDL_CHOLESTEROL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.LISINOPRIL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.METFORMIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.PLATELETS;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.POTASSIUM;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.SODIUM;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.TSH;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.URINE_PROTEIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.WHITE_CELLS;

import java.util.List;

import ws.probal.healthdata.loader.catalog.CatalogDrug;
import ws.probal.healthdata.loader.catalog.CatalogLabTest;

/**
 * What a background patient is usually seen for, so that diagnoses, tests and orders make
 * sense together.
 */
enum ClinicalProfile {

    DIABETES("Diabetes review", List.of("E11.9", "E11.65"),
            List.of(HBA1C, GLUCOSE, CREATININE, URINE_PROTEIN),
            List.of(METFORMIN, INSULIN_GLARGINE)),
    HYPERTENSION("Blood pressure review", List.of("I10"),
            List.of(POTASSIUM, SODIUM, CREATININE, LDL_CHOLESTEROL),
            List.of(LISINOPRIL, AMLODIPINE)),
    ASTHMA("Breathing review", List.of("J45.909"),
            List.of(WHITE_CELLS, C_REACTIVE_PROTEIN),
            List.of(ALBUTEROL)),
    ROUTINE("Routine check", List.of("Z00.00", "M54.50", "J06.9"),
            List.of(HEMOGLOBIN, PLATELETS, CHOLESTEROL, HDL_CHOLESTEROL, TSH, ALT),
            List.of(IBUPROFEN));

    private final String visitReason;
    private final List<String> diagnosisCodes;
    private final List<CatalogLabTest> labTests;
    private final List<CatalogDrug> drugs;

    ClinicalProfile(String visitReason, List<String> diagnosisCodes,
            List<CatalogLabTest> labTests, List<CatalogDrug> drugs) {
        this.visitReason = visitReason;
        this.diagnosisCodes = diagnosisCodes;
        this.labTests = labTests;
        this.drugs = drugs;
    }

    String visitReason() {
        return visitReason;
    }

    List<String> diagnosisCodes() {
        return diagnosisCodes;
    }

    List<CatalogLabTest> labTests() {
        return labTests;
    }

    List<CatalogDrug> drugs() {
        return drugs;
    }
}
