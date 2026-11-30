package ws.probal.healthdata.loader.scenario;

import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.CREATININE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.FUROSEMIDE;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.LISINOPRIL;
import static ws.probal.healthdata.loader.catalog.ReferenceCatalog.POTASSIUM;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.at;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.day;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.number;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticLabResult;
import ws.probal.healthdata.loader.model.SyntheticOrder;
import ws.probal.healthdata.loader.model.SyntheticPatient;

/** Patients with no records, some records and very many records. */
final class RecordCountScenarios {

    private static final int STAYS = 24;
    private static final int VISITS_PER_STAY = 2;
    /** A stay every 70 days, with visits 30 and 50 days after it began. */
    private static final int DAYS_BETWEEN_STAYS = 70;
    private static final LocalDate FIRST_STAY = LocalDate.of(2021, 1, 4);

    private RecordCountScenarios() {
    }

    static SyntheticPatient noEncounters() {
        return new SyntheticPatient(ScenarioPatients.NO_ENCOUNTERS, "Nora", "Mockwell",
                day("1990-06-21"), SexAtBirth.FEMALE, List.of());
    }

    static SyntheticPatient noClinicalRecords() {
        return new SyntheticPatient(ScenarioPatients.NO_CLINICAL_RECORDS, "Omar", "Fakeman",
                day("1975-01-30"), SexAtBirth.MALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-03-02T10:00"),
                                at("2026-03-02T10:20"), "Administrative visit").build(),
                        SyntheticEncounter.outpatient(at("2026-08-17T15:00"),
                                at("2026-08-17T15:15"), null).build()));
    }

    /** 24 stays and 48 visits, each with two diagnoses, two results and two orders. */
    static SyntheticPatient highVolume() {
        List<SyntheticEncounter> encounters = new ArrayList<>();
        for (int stay = 0; stay < STAYS; stay++) {
            LocalDate admitted = FIRST_STAY.plusDays((long) stay * DAYS_BETWEEN_STAYS);
            encounters.add(stay(admitted, stay));
            for (int visit = 0; visit < VISITS_PER_STAY; visit++) {
                encounters.add(visit(admitted.plusDays(30 + 20L * visit), stay + visit));
            }
        }
        encounters.sort(Comparator.comparing(SyntheticEncounter::startedAt));
        return new SyntheticPatient(ScenarioPatients.HIGH_VOLUME, "Lena", "Exampleton",
                day("1948-11-08"), SexAtBirth.FEMALE, encounters);
    }

    private static SyntheticEncounter stay(LocalDate admitted, int number) {
        Instant start = admitted.atTime(8, 0).toInstant(ZoneOffset.UTC);
        Instant end = start.plus(Duration.ofDays(3));
        Instant seen = start.plus(Duration.ofHours(2));
        return withRecords(SyntheticEncounter.inpatient(start, end, "Planned heart failure care")
                        .admission(AdmissionType.ELECTIVE, AdmissionSource.HOME, "Cardiac Ward",
                                start.plus(Duration.ofHours(1)), DischargeDisposition.HOME),
                seen, number, LocalDate.ofInstant(end, ZoneOffset.UTC));
    }

    private static SyntheticEncounter visit(LocalDate date, int number) {
        Instant start = date.atTime(11, 0).toInstant(ZoneOffset.UTC);
        return withRecords(SyntheticEncounter.outpatient(start,
                        start.plus(Duration.ofMinutes(30)), "Heart failure review"),
                start.plus(Duration.ofMinutes(10)), number, date.plusDays(14));
    }

    private static SyntheticEncounter withRecords(SyntheticEncounter.Builder encounter,
            Instant seen, int number, LocalDate ordersEnd) {
        Instant reported = seen.plus(Duration.ofMinutes(90));
        return encounter
                .primary("I50.9", seen)
                .secondary("I10", seen)
                .result(SyntheticLabResult.numeric(POTASSIUM,
                        number("4.0").add(number("0.1").multiply(number("" + number % 8))),
                        seen, reported))
                .result(SyntheticLabResult.numeric(CREATININE,
                        number("0.9").add(number("0.1").multiply(number("" + number % 7))),
                        seen, reported))
                .order(SyntheticOrder.completed(FUROSEMIDE, seen, ordersEnd))
                .order(SyntheticOrder.completed(LISINOPRIL, seen, ordersEnd))
                .build();
    }
}
