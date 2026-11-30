package ws.probal.healthdata.loader.scenario;

import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.ATORVASTATIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.BLOOD_CULTURE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.CHOLESTEROL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.GLUCOSE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.HDL_CHOLESTEROL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.IBUPROFEN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.LDL_CHOLESTEROL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.METFORMIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.POTASSIUM;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.SARS_COV_2;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.SODIUM;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.TSH;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.WHITE_CELLS;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.at;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.day;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.number;

import java.time.LocalDate;
import java.util.List;

import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticLabResult;
import ws.probal.healthdata.loader.model.SyntheticOrder;
import ws.probal.healthdata.loader.model.SyntheticPatient;

/** Cases about lab results and medication orders. */
final class ClinicalRecordScenarios {

    private ClinicalRecordScenarios() {
    }

    /**
     * Corrected, cancelled, textual, one-sided, unflagged and critical results, and one
     * reported in a unit that differs from the test's default.
     */
    static SyntheticPatient labVariety() {
        var collected = at("2026-04-06T08:10");
        var reported = at("2026-04-06T11:30");
        return new SyntheticPatient(ScenarioPatients.LAB_VARIETY, "Mei", "Dummyfield",
                day("1983-07-25"), SexAtBirth.FEMALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-04-06T08:00"),
                                        at("2026-04-06T08:45"), "Laboratory review")
                                .primary("E78.5", at("2026-04-06T08:30"))
                                .result(SyntheticLabResult.numeric(POTASSIUM, number("2.2"),
                                        collected, reported))
                                .result(SyntheticLabResult.numeric(SODIUM, number("163"),
                                        collected, reported))
                                .result(SyntheticLabResult.numeric(GLUCOSE, number("92"),
                                        collected, at("2026-04-07T09:00")).corrected())
                                .result(SyntheticLabResult.cancelled(TSH, collected))
                                .result(SyntheticLabResult.numeric(CHOLESTEROL, number("236"),
                                        collected, reported))
                                .result(SyntheticLabResult.numeric(LDL_CHOLESTEROL, number("151"),
                                        collected, reported).unflagged())
                                .result(SyntheticLabResult.numeric(HDL_CHOLESTEROL, number("34"),
                                        collected, reported))
                                // 10*9/L and 10*3/uL are two spellings of the same quantity.
                                .result(SyntheticLabResult.numeric(WHITE_CELLS, number("7.2"),
                                        collected, reported).inUnit("10*9/L"))
                                .result(SyntheticLabResult.textual(SARS_COV_2, false,
                                        collected, reported))
                                .result(SyntheticLabResult.textual(BLOOD_CULTURE, true,
                                        collected, at("2026-04-08T07:00")))
                                .build()));
    }

    /**
     * A stopped order, a repeated order and an active order with a planned end one year after
     * the "as of" date.
     */
    static SyntheticPatient orderVariety(LocalDate asOfDate) {
        return new SyntheticPatient(ScenarioPatients.ORDER_VARIETY, "Tariq", "Pretendson",
                day("1959-10-03"), SexAtBirth.MALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-01-19T14:00"),
                                        at("2026-01-19T14:30"), "Diabetes review")
                                .primary("E11.65", at("2026-01-19T14:15"))
                                .order(SyntheticOrder.completed(METFORMIN, at("2026-01-19T14:20"),
                                        day("2026-04-19")))
                                .order(SyntheticOrder.stopped(IBUPROFEN, at("2026-01-19T14:20"),
                                        day("2026-01-24")))
                                .build(),
                        SyntheticEncounter.outpatient(at("2026-04-20T14:00"),
                                        at("2026-04-20T14:20"), "Medication renewal")
                                .primary("E11.9", at("2026-04-20T14:10"))
                                .secondary("E78.5", at("2026-04-20T14:10"))
                                .order(SyntheticOrder.active(METFORMIN, at("2026-04-20T14:15")))
                                .order(SyntheticOrder.activeUntil(ATORVASTATIN,
                                        at("2026-04-20T14:15"), asOfDate.plusYears(1)))
                                .build()));
    }
}
