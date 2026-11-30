package ws.probal.healthdata.loader.catalog;

import java.math.BigDecimal;
import java.util.List;

/**
 * The reference data of the dataset.
 *
 * <p>Diagnosis codes and descriptions were checked against the CMS "2027 Code Descriptions
 * in Tabular Order" release of ICD-10-CM, and LOINC codes against the LOINC search of the
 * US National Library of Medicine, both on 2026-11-30.
 *
 * <p>This material contains content from LOINC (http://loinc.org). LOINC is copyright
 * 1995-2026, Regenstrief Institute, Inc. and the Logical Observation Identifiers Names and
 * Codes (LOINC) Committee and is available at no cost under the license at
 * http://loinc.org/license. LOINC is a registered United States trademark of Regenstrief
 * Institute, Inc.
 */
public final class ReferenceCatalog {

    public static final List<CatalogDiagnosisCode> DIAGNOSIS_CODES = List.of(
            code("A41.9", "Sepsis, unspecified organism"),
            code("D64.9", "Anemia, unspecified"),
            code("E03.9", "Hypothyroidism, unspecified"),
            code("E11.65", "Type 2 diabetes mellitus with hyperglycemia"),
            code("E11.9", "Type 2 diabetes mellitus without complications"),
            code("E78.5", "Hyperlipidemia, unspecified"),
            code("E86.0", "Dehydration"),
            code("E87.6", "Hypokalemia"),
            code("F32.A", "Depression, unspecified"),
            code("F41.1", "Generalized anxiety disorder"),
            code("I10", "Essential (primary) hypertension"),
            code("I21.4", "Non-ST elevation (NSTEMI) myocardial infarction"),
            code("I48.91", "Unspecified atrial fibrillation"),
            code("I50.9", "Heart failure, unspecified"),
            code("I63.9", "Cerebral infarction, unspecified"),
            code("J06.9", "Acute upper respiratory infection, unspecified"),
            code("J18.9", "Pneumonia, unspecified organism"),
            code("J44.9", "Chronic obstructive pulmonary disease, unspecified"),
            code("J45.909", "Unspecified asthma, uncomplicated"),
            code("K21.9", "Gastro-esophageal reflux disease without esophagitis"),
            code("L03.115", "Cellulitis of right lower limb"),
            code("M54.50", "Low back pain, unspecified"),
            code("N17.9", "Acute kidney failure, unspecified"),
            code("N18.31", "Chronic kidney disease, stage 3a"),
            code("N39.0", "Urinary tract infection, site not specified"),
            code("R05.9", "Cough, unspecified"),
            code("R07.9", "Chest pain, unspecified"),
            code("R50.9", "Fever, unspecified"),
            code("S72.001A", "Fracture of unspecified part of neck of right femur, "
                    + "initial encounter for closed fracture"),
            code("Z00.00", "Encounter for general adult medical examination without "
                    + "abnormal findings"),
            code("Z00.110", "Health examination for newborn under 8 days old"));

    public static final CatalogLabTest HBA1C =
            numeric("4548-4", "Hemoglobin A1c", "%", "4.0", "5.6", null, null);
    public static final CatalogLabTest WHITE_CELLS = numeric("6690-2",
            "White blood cell count", "10*3/uL", "4.0", "11.0", "2.0", "30.0");
    public static final CatalogLabTest POTASSIUM = numeric("2823-3",
            "Potassium, serum or plasma", "mmol/L", "3.5", "5.1", "2.5", "6.5");
    public static final CatalogLabTest SODIUM = numeric("2951-2",
            "Sodium, serum or plasma", "mmol/L", "135", "145", "120", "160");
    public static final CatalogLabTest GLUCOSE = numeric("2345-7",
            "Glucose, serum or plasma", "mg/dL", "70", "99", "40", "500");
    public static final CatalogLabTest CREATININE = numeric("2160-0",
            "Creatinine, serum or plasma", "mg/dL", "0.6", "1.3", null, "7.4");
    public static final CatalogLabTest HEMOGLOBIN =
            numeric("718-7", "Hemoglobin", "g/dL", "12.0", "17.5", "7.0", "20.0");
    public static final CatalogLabTest PLATELETS =
            numeric("777-3", "Platelet count", "10*3/uL", "150", "450", "20", "1000");
    public static final CatalogLabTest CHOLESTEROL =
            numeric("2093-3", "Cholesterol, total", "mg/dL", null, "200", null, null);
    public static final CatalogLabTest LDL_CHOLESTEROL =
            numeric("13457-7", "LDL cholesterol, calculated", "mg/dL", null, "100", null, null);
    public static final CatalogLabTest HDL_CHOLESTEROL =
            numeric("2085-9", "HDL cholesterol", "mg/dL", "40", null, null, null);
    public static final CatalogLabTest TSH = numeric("3016-3",
            "Thyroid stimulating hormone", "m[IU]/L", "0.4", "4.0", null, null);
    public static final CatalogLabTest ALT =
            numeric("1742-6", "Alanine aminotransferase", "U/L", "7", "56", null, null);
    public static final CatalogLabTest C_REACTIVE_PROTEIN =
            numeric("1988-5", "C-reactive protein", "mg/L", null, "10.0", null, null);
    public static final CatalogLabTest URINE_PROTEIN =
            textual("5804-0", "Protein, urine test strip", "mg/dL", "Negative", "2+");
    public static final CatalogLabTest BLOOD_CULTURE = textual("600-7", "Blood culture", null,
            "No growth", "Gram-positive cocci isolated");
    public static final CatalogLabTest SARS_COV_2 = textual("94500-6",
            "SARS-CoV-2 RNA, respiratory", null, "Not detected", "Detected");

    public static final List<CatalogLabTest> LAB_TESTS = List.of(HBA1C, WHITE_CELLS, POTASSIUM,
            SODIUM, GLUCOSE, CREATININE, HEMOGLOBIN, PLATELETS, CHOLESTEROL, LDL_CHOLESTEROL,
            HDL_CHOLESTEROL, TSH, ALT, C_REACTIVE_PROTEIN, URINE_PROTEIN, BLOOD_CULTURE,
            SARS_COV_2);

    public static final CatalogDrug METFORMIN = drug("Metformin", "500 mg", "Oral tablet",
            "500", DoseUnit.MG, Route.ORAL, Frequency.BID);
    public static final CatalogDrug LISINOPRIL = drug("Lisinopril", "10 mg", "Oral tablet",
            "10", DoseUnit.MG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug CEFTRIAXONE = drug("Ceftriaxone", "1 g",
            "Powder for injection", "1", DoseUnit.G, Route.IV, Frequency.DAILY);
    public static final CatalogDrug POTASSIUM_CHLORIDE = drug("Potassium chloride", "20 mEq",
            "Extended-release oral tablet", "20", DoseUnit.MEQ, Route.ORAL, Frequency.BID);
    public static final CatalogDrug AMLODIPINE = drug("Amlodipine", "5 mg", "Oral tablet",
            "5", DoseUnit.MG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug ATORVASTATIN = drug("Atorvastatin", "20 mg", "Oral tablet",
            "20", DoseUnit.MG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug METOPROLOL = drug("Metoprolol tartrate", "25 mg",
            "Oral tablet", "25", DoseUnit.MG, Route.ORAL, Frequency.BID);
    public static final CatalogDrug FUROSEMIDE = drug("Furosemide", "40 mg", "Oral tablet",
            "40", DoseUnit.MG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug APIXABAN = drug("Apixaban", "5 mg", "Oral tablet",
            "5", DoseUnit.MG, Route.ORAL, Frequency.BID);
    public static final CatalogDrug AMOXICILLIN = drug("Amoxicillin", "500 mg", "Oral capsule",
            "500", DoseUnit.MG, Route.ORAL, Frequency.TID);
    public static final CatalogDrug AZITHROMYCIN = drug("Azithromycin", "500 mg",
            "Oral tablet", "500", DoseUnit.MG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug ACETAMINOPHEN = drug("Acetaminophen", "500 mg",
            "Oral tablet", "500", DoseUnit.MG, Route.ORAL, Frequency.AS_NEEDED);
    public static final CatalogDrug IBUPROFEN = drug("Ibuprofen", "400 mg", "Oral tablet",
            "400", DoseUnit.MG, Route.ORAL, Frequency.AS_NEEDED);
    public static final CatalogDrug ALBUTEROL = drug("Albuterol", "90 mcg per actuation",
            "Metered dose inhaler", "180", DoseUnit.MCG, Route.INHALED, Frequency.AS_NEEDED);
    public static final CatalogDrug PREDNISONE = drug("Prednisone", "20 mg", "Oral tablet",
            "40", DoseUnit.MG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug INSULIN_GLARGINE = drug("Insulin glargine",
            "100 units per mL", "Injectable solution", "10", DoseUnit.UNITS,
            Route.SUBCUTANEOUS, Frequency.DAILY);
    public static final CatalogDrug ENOXAPARIN = drug("Enoxaparin", "40 mg per 0.4 mL",
            "Prefilled syringe", "40", DoseUnit.MG, Route.SUBCUTANEOUS, Frequency.DAILY);
    public static final CatalogDrug LEVOTHYROXINE = drug("Levothyroxine", "50 mcg",
            "Oral tablet", "50", DoseUnit.MCG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug OMEPRAZOLE = drug("Omeprazole", "20 mg",
            "Delayed-release oral capsule", "20", DoseUnit.MG, Route.ORAL, Frequency.DAILY);
    public static final CatalogDrug SERTRALINE = drug("Sertraline", "50 mg", "Oral tablet",
            "50", DoseUnit.MG, Route.ORAL, Frequency.DAILY);

    public static final List<CatalogDrug> DRUGS = List.of(METFORMIN, LISINOPRIL, CEFTRIAXONE,
            POTASSIUM_CHLORIDE, AMLODIPINE, ATORVASTATIN, METOPROLOL, FUROSEMIDE, APIXABAN,
            AMOXICILLIN, AZITHROMYCIN, ACETAMINOPHEN, IBUPROFEN, ALBUTEROL, PREDNISONE,
            INSULIN_GLARGINE, ENOXAPARIN, LEVOTHYROXINE, OMEPRAZOLE, SERTRALINE);

    private ReferenceCatalog() {
    }

    private static CatalogDiagnosisCode code(String code, String description) {
        return new CatalogDiagnosisCode(code, description);
    }

    private static CatalogLabTest numeric(String loincCode, String name, String unit,
            String low, String high, String criticalLow, String criticalHigh) {
        return new CatalogLabTest(loincCode, name, unit, decimal(low), decimal(high),
                decimal(criticalLow), decimal(criticalHigh), null, null);
    }

    private static CatalogLabTest textual(String loincCode, String name, String unit,
            String normalText, String abnormalText) {
        return new CatalogLabTest(loincCode, name, unit, null, null, null, null, normalText,
                abnormalText);
    }

    private static CatalogDrug drug(String name, String strength, String form, String dose,
            DoseUnit unit, Route route, Frequency frequency) {
        return new CatalogDrug(name, strength, form, decimal(dose), unit, route, frequency);
    }

    private static BigDecimal decimal(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}
