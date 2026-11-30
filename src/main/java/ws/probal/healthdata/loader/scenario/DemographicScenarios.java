package ws.probal.healthdata.loader.scenario;

import static ws.probal.healthdata.loader.scenario.ScenarioValues.at;
import static ws.probal.healthdata.loader.scenario.ScenarioValues.day;

import java.util.List;

import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.loader.model.SyntheticEncounter;
import ws.probal.healthdata.loader.model.SyntheticPatient;

/** Cases about age, sex at birth and identical names. */
final class DemographicScenarios {

    private DemographicScenarios() {
    }

    /**
     * A first outpatient check. A birth stay is left out because no admission source in the
     * schema describes being born in hospital.
     */
    static SyntheticPatient newborn() {
        return new SyntheticPatient(ScenarioPatients.NEWBORN, "Sofia", "Specimen",
                day("2026-11-25"), SexAtBirth.FEMALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-11-27T10:00"),
                                        at("2026-11-27T10:30"), "Newborn check")
                                .primary("Z00.110", at("2026-11-27T10:15"))
                                .build()));
    }

    static SyntheticPatient leapDayBirth() {
        return new SyntheticPatient(ScenarioPatients.LEAP_DAY_BIRTH, "Kwame", "Fictional",
                day("1996-02-29"), SexAtBirth.UNKNOWN, List.of(
                        SyntheticEncounter.outpatient(at("2026-02-28T16:00"),
                                        at("2026-02-28T16:20"), "Annual check")
                                .primary("Z00.00", at("2026-02-28T16:10"))
                                .build()));
    }

    static SyntheticPatient firstNamesake() {
        return new SyntheticPatient(ScenarioPatients.FIRST_NAMESAKE, "Sam", "Notreal",
                day("1980-04-02"), SexAtBirth.MALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-07-08T09:00"),
                                        at("2026-07-08T09:20"), "Back pain")
                                .primary("M54.50", at("2026-07-08T09:10"))
                                .build()));
    }

    static SyntheticPatient secondNamesake() {
        return new SyntheticPatient(ScenarioPatients.SECOND_NAMESAKE, "Sam", "Notreal",
                day("1994-09-17"), SexAtBirth.FEMALE, List.of(
                        SyntheticEncounter.outpatient(at("2026-09-23T11:00"),
                                        at("2026-09-23T11:25"), "Cough")
                                .primary("R05.9", at("2026-09-23T11:15"))
                                .build()));
    }
}
