package ws.probal.healthdata.loader.scenario;

import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.ACETAMINOPHEN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.CEFTRIAXONE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.ENOXAPARIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.HEMOGLOBIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.WHITE_CELLS;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.at;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.day;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.number;

import java.util.List;

import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticLabResult;
import ws.probal.healthdata.loader.model.SyntheticOrder;
import ws.probal.healthdata.loader.model.SyntheticPatient;

/** Cases about encounters and inpatient stays. */
final class EncounterScenarios {

    private EncounterScenarios() {
    }

    /**
     * In order: an emergency visit without admission, back-to-back stays, a stay across a year
     * boundary, an inpatient encounter without an admission (the schema allows it) and an
     * emergency visit that became an admission.
     */
    static SyntheticPatient encounterPaths() {
        return new SyntheticPatient(ScenarioPatients.ENCOUNTER_PATHS, "Mateo", "Placeholder",
                day("1962-04-17"), SexAtBirth.MALE, List.of(
                        SyntheticEncounter.emergency(at("2024-11-03T22:15"),
                                        at("2024-11-04T01:40"), "Chest pain")
                                .primary("R07.9", at("2024-11-03T22:50"))
                                .order(SyntheticOrder.completed(ACETAMINOPHEN,
                                        at("2024-11-03T23:00"), day("2024-11-06")))
                                .build(),
                        SyntheticEncounter.inpatient(at("2025-03-01T09:00"),
                                        at("2025-03-05T12:00"), "Heart attack")
                                .admission(AdmissionType.URGENT, AdmissionSource.HOME,
                                        "Medical Ward B", at("2025-03-01T09:30"),
                                        DischargeDisposition.TRANSFER)
                                .primary("I21.4", at("2025-03-01T10:00"))
                                .order(SyntheticOrder.completed(ENOXAPARIN,
                                        at("2025-03-01T10:15"), day("2025-03-05")))
                                .build(),
                        SyntheticEncounter.inpatient(at("2025-03-05T12:00"),
                                        at("2025-03-12T10:00"), "Continued cardiac care")
                                .admission(AdmissionType.URGENT, AdmissionSource.TRANSFER,
                                        "Cardiac Ward", at("2025-03-05T12:00"),
                                        DischargeDisposition.REHAB)
                                .primary("I21.4", at("2025-03-05T13:00"))
                                .build(),
                        SyntheticEncounter.inpatient(at("2025-12-29T18:00"),
                                        at("2026-01-03T11:00"), "Leg infection")
                                .admission(AdmissionType.URGENT, AdmissionSource.HOME,
                                        "Medical Ward A", at("2025-12-29T19:00"),
                                        DischargeDisposition.HOME)
                                .primary("L03.115", at("2025-12-29T19:30"))
                                .result(SyntheticLabResult.numeric(WHITE_CELLS, number("13.4"),
                                        at("2025-12-31T23:50"), at("2026-01-01T00:40")))
                                .order(SyntheticOrder.completed(CEFTRIAXONE,
                                        at("2025-12-29T19:45"), day("2026-01-03")))
                                .build(),
                        SyntheticEncounter.inpatient(at("2026-03-10T08:00"),
                                        at("2026-03-11T08:00"), "Overnight observation")
                                .primary("R07.9", at("2026-03-10T09:00"))
                                .build(),
                        SyntheticEncounter.inpatient(at("2026-07-20T00:00"),
                                        at("2026-07-24T00:00"), "Dehydration")
                                .admission(AdmissionType.EMERGENCY, AdmissionSource.EMERGENCY_DEPT,
                                        "Medical Ward A", at("2026-07-20T04:00"),
                                        DischargeDisposition.HOME)
                                .primary("E86.0", at("2026-07-20T04:30"))
                                .build()));
    }

    static SyntheticPatient ongoingEmergency() {
        return new SyntheticPatient(ScenarioPatients.ONGOING_EMERGENCY, "Priya", "Synthetica",
                day("2001-12-05"), SexAtBirth.FEMALE, List.of(
                        SyntheticEncounter.emergency(at("2026-11-30T09:00"), null, "Fever")
                                .primary("R50.9", at("2026-11-30T09:20"))
                                .result(SyntheticLabResult.pending(WHITE_CELLS,
                                        at("2026-11-30T09:30")))
                                .order(SyntheticOrder.active(ACETAMINOPHEN,
                                        at("2026-11-30T09:40")))
                                .build()));
    }

    /** Nothing follows the last stay, and no order stays active. */
    static SyntheticPatient deceased() {
        return new SyntheticPatient(ScenarioPatients.DECEASED, "Jonas", "Demoworth",
                day("1934-02-11"), SexAtBirth.MALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-06-09T13:00"),
                                        at("2026-06-09T13:30"), "Tiredness")
                                .primary("D64.9", at("2026-06-09T13:20"))
                                .result(SyntheticLabResult.numeric(HEMOGLOBIN, number("10.4"),
                                        at("2026-06-09T13:10"), at("2026-06-09T16:00")))
                                .build(),
                        SyntheticEncounter.inpatient(at("2026-09-14T03:20"),
                                        at("2026-09-20T05:45"), "Sepsis")
                                .admission(AdmissionType.EMERGENCY, AdmissionSource.EMERGENCY_DEPT,
                                        "Intensive Care", at("2026-09-14T05:00"),
                                        DischargeDisposition.DECEASED)
                                .primary("A41.9", at("2026-09-14T05:30"))
                                .secondary("N17.9", at("2026-09-15T08:00"))
                                .order(SyntheticOrder.stopped(CEFTRIAXONE,
                                        at("2026-09-14T05:40"), day("2026-09-20")))
                                .build()));
    }
}
