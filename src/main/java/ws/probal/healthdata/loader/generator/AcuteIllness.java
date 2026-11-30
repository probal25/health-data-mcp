package ws.probal.healthdata.loader.generator;

import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.AZITHROMYCIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.CEFTRIAXONE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.FUROSEMIDE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.PREDNISONE;

import java.util.List;

import ws.probal.healthdata.loader.catalog.CatalogDrug;

/** A reason for a generated inpatient stay, with the drug ordered for it. */
enum AcuteIllness {

    PNEUMONIA("Fever and cough", "J18.9", CEFTRIAXONE),
    URINARY_INFECTION("Urinary symptoms", "N39.0", CEFTRIAXONE),
    HEART_FAILURE("Breathlessness", "I50.9", FUROSEMIDE),
    LEG_INFECTION("Painful red leg", "L03.115", CEFTRIAXONE),
    LUNG_DISEASE("Worsening breathing", "J44.9", PREDNISONE),
    THROAT_INFECTION("Sore throat and fever", "J06.9", AZITHROMYCIN);

    static final List<AcuteIllness> ALL = List.of(values());

    private final String reason;
    private final String diagnosisCode;
    private final CatalogDrug drug;

    AcuteIllness(String reason, String diagnosisCode, CatalogDrug drug) {
        this.reason = reason;
        this.diagnosisCode = diagnosisCode;
        this.drug = drug;
    }

    String reason() {
        return reason;
    }

    String diagnosisCode() {
        return diagnosisCode;
    }

    CatalogDrug drug() {
        return drug;
    }
}
