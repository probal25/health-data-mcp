package ws.probal.healthdata.loader.scenario;

import java.time.LocalDate;
import java.util.List;

import ws.probal.healthdata.loader.model.SyntheticPatient;

/**
 * Every hand-written patient. Their history is fixed. Only the planned end of an active
 * order follows the "as of" date.
 */
public final class ScenarioPatients {

    /** The first date the fixed histories are complete. */
    public static final LocalDate EARLIEST_AS_OF_DATE = LocalDate.of(2026, 11, 30);

    /** The outpatient with diabetes of architecture section 6.7. */
    public static final String EXAMPLE_OUTPATIENT = "SYN-000001";
    /** The ongoing inpatient of architecture section 6.7, with a pending result. */
    public static final String EXAMPLE_INPATIENT = "SYN-000002";
    public static final String NO_ENCOUNTERS = "SYN-000003";
    public static final String NO_CLINICAL_RECORDS = "SYN-000004";
    /** More records of each kind than one call can return. */
    public static final String HIGH_VOLUME = "SYN-000005";
    public static final String ENCOUNTER_PATHS = "SYN-000006";
    public static final String ONGOING_EMERGENCY = "SYN-000007";
    public static final String DECEASED = "SYN-000008";
    public static final String LAB_VARIETY = "SYN-000009";
    public static final String ORDER_VARIETY = "SYN-000010";
    public static final String NEWBORN = "SYN-000011";
    public static final String LEAP_DAY_BIRTH = "SYN-000012";
    /** Shares a name with {@link #SECOND_NAMESAKE}. */
    public static final String FIRST_NAMESAKE = "SYN-000013";
    public static final String SECOND_NAMESAKE = "SYN-000014";
    /** Very long and instruction-like free text. */
    public static final String FREE_TEXT = "SYN-000015";

    private ScenarioPatients() {
    }

    /** The patients in order of their MRN. */
    public static List<SyntheticPatient> all(LocalDate asOfDate) {
        return List.of(
                ExampleScenarios.outpatient(),
                ExampleScenarios.inpatient(),
                RecordCountScenarios.noEncounters(),
                RecordCountScenarios.noClinicalRecords(),
                RecordCountScenarios.highVolume(),
                EncounterScenarios.encounterPaths(),
                EncounterScenarios.ongoingEmergency(),
                EncounterScenarios.deceased(),
                ClinicalRecordScenarios.labVariety(),
                ClinicalRecordScenarios.orderVariety(asOfDate),
                DemographicScenarios.newborn(),
                DemographicScenarios.leapDayBirth(),
                DemographicScenarios.firstNamesake(),
                DemographicScenarios.secondNamesake(),
                FreeTextScenarios.freeText());
    }
}
