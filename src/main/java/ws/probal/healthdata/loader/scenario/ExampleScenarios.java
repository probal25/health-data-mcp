package ws.probal.healthdata.loader.scenario;

import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.CEFTRIAXONE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.HBA1C;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.LISINOPRIL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.METFORMIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.POTASSIUM;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.POTASSIUM_CHLORIDE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.URINE_PROTEIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.WHITE_CELLS;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.at;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.day;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.number;

import java.util.List;

import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticLabResult;
import ws.probal.healthdata.loader.model.SyntheticOrder;
import ws.probal.healthdata.loader.model.SyntheticPatient;

/** The two patients of architecture section 6.7. */
final class ExampleScenarios {

    private ExampleScenarios() {
    }

    static SyntheticPatient outpatient() {
        return new SyntheticPatient(ScenarioPatients.EXAMPLE_OUTPATIENT, "Asha", "Testpatient",
                day("1968-03-14"), SexAtBirth.FEMALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-05-11T09:00"),
                                        at("2026-05-11T09:30"), "Diabetes review")
                                .primary("E11.9", at("2026-05-11T09:20"))
                                .result(SyntheticLabResult.numeric(HBA1C, number("8.4"),
                                        at("2026-05-11T09:15"), at("2026-05-11T13:00")))
                                .order(SyntheticOrder.active(METFORMIN, at("2026-05-11T09:25")))
                                .build(),
                        SyntheticEncounter.outpatient(at("2026-10-12T09:00"),
                                        at("2026-10-12T09:25"), "Follow-up")
                                .primary("E11.9", at("2026-10-12T09:15"))
                                .secondary("I10", at("2026-10-12T09:15"))
                                .result(SyntheticLabResult.numeric(HBA1C, number("7.8"),
                                        at("2026-10-12T09:10"), at("2026-10-12T12:40")))
                                .result(SyntheticLabResult.textual(URINE_PROTEIN, false,
                                        at("2026-10-12T09:10"), at("2026-10-12T10:05")))
                                .order(SyntheticOrder.active(LISINOPRIL, at("2026-10-12T09:20")))
                                .build()));
    }

    static SyntheticPatient inpatient() {
        return new SyntheticPatient(ScenarioPatients.EXAMPLE_INPATIENT, "Ravi", "Sampleson",
                day("1951-09-02"), SexAtBirth.MALE, List.of(
                        SyntheticEncounter.inpatient(at("2026-11-28T14:10"), null,
                                        "Fever and cough")
                                .admission(AdmissionType.EMERGENCY, AdmissionSource.EMERGENCY_DEPT,
                                        "Medical Ward A", at("2026-11-28T17:30"), null)
                                .primary("J18.9", at("2026-11-28T17:30"))
                                .secondary("E87.6", at("2026-11-28T17:30"))
                                .result(SyntheticLabResult.numeric(WHITE_CELLS, number("15.2"),
                                        at("2026-11-28T14:40"), at("2026-11-28T15:20")))
                                .result(SyntheticLabResult.numeric(POTASSIUM, number("3.1"),
                                        at("2026-11-28T14:40"), at("2026-11-28T15:25")))
                                .result(SyntheticLabResult.pending(POTASSIUM,
                                        at("2026-11-30T06:00")))
                                .order(SyntheticOrder.active(CEFTRIAXONE, at("2026-11-28T17:45")))
                                .order(SyntheticOrder.completed(POTASSIUM_CHLORIDE,
                                        at("2026-11-28T17:45"), day("2026-11-29")))
                                .build()));
    }
}
