package ws.probal.healthdata.loader.generator;

import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.ACETAMINOPHEN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.C_REACTIVE_PROTEIN;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.POTASSIUM;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.SODIUM;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.WHITE_CELLS;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;
import ws.probal.healthdata.loader.catalog.CatalogDrug;
import ws.probal.healthdata.loader.catalog.CatalogLabTest;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticLabResult;
import ws.probal.healthdata.loader.model.SyntheticOrder;

/**
 * Five years of encounters for one patient. The time is cut into equal slots with at most one
 * encounter each, so encounters never overlap and the finished ones end at least ten days
 * before the "as of" date.
 */
final class HistoryGenerator {

    private static final int YEARS = 5;
    private static final int ONGOING_PERCENT = 5;
    /** Longer than the longest stay, and the margin left at the end of each slot. */
    private static final int SLOT_MARGIN_DAYS = 20;
    private static final int LONGEST_STAY_DAYS = 10;
    private static final int CHRONIC_COURSE_DAYS = 90;
    private static final List<CatalogLabTest> INPATIENT_TESTS =
            List.of(WHITE_CELLS, C_REACTIVE_PROTEIN, POTASSIUM, SODIUM);

    private final SeededChoices choices;
    private final LocalDate asOfDate;
    private final ClinicalProfile profile;
    private final CatalogDrug chronicDrug;

    HistoryGenerator(SeededChoices choices, LocalDate asOfDate) {
        this.choices = choices;
        this.asOfDate = asOfDate;
        this.profile = choices.oneOf(List.of(ClinicalProfile.values()));
        this.chronicDrug = choices.oneOf(profile.drugs());
    }

    List<SyntheticEncounter> generate(HistoryDensity density) {
        int count = choices.between(density.minEncounters(), density.maxEncounters());
        LocalDate first = asOfDate.minusYears(YEARS);
        int slotDays = (int) ChronoUnit.DAYS.between(first, asOfDate) / count;
        boolean ongoing = choices.chance(ONGOING_PERCENT);

        // The last visit with the long-term drug leaves the one active order.
        List<Plan> plans = new ArrayList<>();
        int lastPrescription = -1;
        for (int slot = 0; slot < count; slot++) {
            LocalDate date = first.plusDays(
                    (long) slot * slotDays + choices.between(0, slotDays - SLOT_MARGIN_DAYS));
            Instant start = date.atTime(choices.between(7, 16), choices.between(0, 59))
                    .toInstant(ZoneOffset.UTC);
            int roll = choices.between(0, 99);
            Kind kind = roll < density.inpatientPercent() ? Kind.INPATIENT
                    : roll < density.inpatientPercent() + 10 ? Kind.EMERGENCY : Kind.VISIT;
            boolean prescribes = kind == Kind.VISIT && choices.chance(60);
            if (prescribes) {
                lastPrescription = slot;
            }
            plans.add(new Plan(kind, start, prescribes));
        }

        List<SyntheticEncounter> encounters = new ArrayList<>();
        for (int slot = 0; slot < plans.size(); slot++) {
            Plan plan = plans.get(slot);
            encounters.add(switch (plan.kind()) {
                case INPATIENT -> stay(plan.start(), plan.start().plus(
                        Duration.ofDays(choices.between(1, LONGEST_STAY_DAYS))));
                case EMERGENCY -> emergency(plan.start());
                case VISIT -> visit(plan.start(), plan.prescribes(), slot == lastPrescription);
            });
        }
        if (ongoing) {
            Instant start = asOfDate.minusDays(choices.between(1, 6))
                    .atTime(choices.between(7, 16), 0).toInstant(ZoneOffset.UTC);
            encounters.add(stay(start, null));
        }
        return encounters;
    }

    private SyntheticEncounter visit(Instant start, boolean prescribes, boolean current) {
        Instant end = start.plus(Duration.ofMinutes(choices.between(20, 60)));
        var encounter = SyntheticEncounter.outpatient(start, end, profile.visitReason())
                .primary(choices.oneOf(profile.diagnosisCodes()), after(start, 15));
        for (int test = choices.between(0, 3); test > 0; test--) {
            encounter.result(LabResultGenerator.reported(choices,
                    choices.oneOf(profile.labTests()), after(start, choices.between(5, 14))));
        }
        if (prescribes) {
            encounter.order(longTermOrder(after(start, 18), current));
        }
        return encounter.build();
    }

    private SyntheticOrder longTermOrder(Instant orderedAt, boolean current) {
        if (current) {
            return SyntheticOrder.active(chronicDrug, orderedAt);
        }
        LocalDate ordered = LocalDate.ofInstant(orderedAt, ZoneOffset.UTC);
        LocalDate courseEnd = ordered.plusDays(CHRONIC_COURSE_DAYS);
        if (courseEnd.isAfter(asOfDate)) {
            courseEnd = asOfDate;
        }
        return choices.chance(10)
                ? SyntheticOrder.stopped(chronicDrug, orderedAt,
                        ordered.plusDays(choices.between(1, 9)))
                : SyntheticOrder.completed(chronicDrug, orderedAt, courseEnd);
    }

    private SyntheticEncounter emergency(Instant start) {
        Instant end = start.plus(Duration.ofMinutes(choices.between(120, 600)));
        boolean fever = choices.chance(50);
        Instant orderedAt = after(start, 60);
        return SyntheticEncounter.emergency(start, end, fever ? "Fever" : "Chest pain")
                .primary(fever ? "R50.9" : "R07.9", after(start, 45))
                .result(LabResultGenerator.reported(choices, WHITE_CELLS, after(start, 30)))
                .order(SyntheticOrder.completed(ACETAMINOPHEN, orderedAt,
                        LocalDate.ofInstant(orderedAt, ZoneOffset.UTC).plusDays(3)))
                .build();
    }

    /** A finished stay, or an ongoing one when {@code end} is {@code null}. */
    private SyntheticEncounter stay(Instant start, Instant end) {
        AcuteIllness illness = choices.oneOf(AcuteIllness.ALL);
        boolean throughEmergency = choices.chance(60);
        DischargeDisposition disposition = end == null ? null
                : choices.chance(85) ? DischargeDisposition.HOME
                        : choices.oneOf(List.of(DischargeDisposition.REHAB,
                                DischargeDisposition.TRANSFER));
        var encounter = SyntheticEncounter.inpatient(start, end, illness.reason())
                .admission(throughEmergency ? AdmissionType.EMERGENCY
                                : choices.oneOf(List.of(AdmissionType.URGENT,
                                        AdmissionType.ELECTIVE)),
                        throughEmergency ? AdmissionSource.EMERGENCY_DEPT : AdmissionSource.HOME,
                        choices.oneOf(List.of("Medical Ward A", "Medical Ward B",
                                "Short Stay Unit")),
                        after(start, choices.between(30, 180)), disposition)
                .primary(illness.diagnosisCode(), after(start, 200));
        if (profile != ClinicalProfile.ROUTINE) {
            encounter.secondary(profile.diagnosisCodes().getFirst(), after(start, 200));
        }
        for (CatalogLabTest test : INPATIENT_TESTS) {
            if (choices.chance(60)) {
                encounter.result(LabResultGenerator.reported(choices, test, after(start, 60)));
            }
        }
        Instant orderedAt = after(start, 210);
        if (end == null) {
            encounter.result(SyntheticLabResult.pending(WHITE_CELLS,
                    asOfDate.atTime(6, 0).toInstant(ZoneOffset.UTC)));
            encounter.order(SyntheticOrder.active(illness.drug(), orderedAt));
        } else {
            encounter.order(SyntheticOrder.completed(illness.drug(), orderedAt,
                    LocalDate.ofInstant(end, ZoneOffset.UTC)));
        }
        return encounter.build();
    }

    private static Instant after(Instant start, int minutes) {
        return start.plus(Duration.ofMinutes(minutes));
    }

    private enum Kind {
        VISIT, EMERGENCY, INPATIENT
    }

    private record Plan(Kind kind, Instant start, boolean prescribes) {
    }
}
