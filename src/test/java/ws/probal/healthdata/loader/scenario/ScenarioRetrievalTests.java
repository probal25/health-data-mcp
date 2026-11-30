package ws.probal.healthdata.loader.scenario;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import ws.probal.healthdata.application.result.PatientSummary;
import ws.probal.healthdata.application.service.AdmissionService;
import ws.probal.healthdata.application.service.DiagnosisService;
import ws.probal.healthdata.application.service.LabResultService;
import ws.probal.healthdata.application.service.MedicationOrderService;
import ws.probal.healthdata.application.service.PatientSummaryService;
import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;
import ws.probal.healthdata.domain.encounter.EncounterClass;
import ws.probal.healthdata.domain.lab.AbnormalFlag;
import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.lab.LabResultStatus;
import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.medication.MedicationStatus;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.loader.run.DatasetSize;
import ws.probal.healthdata.support.RetrievalTest;
import ws.probal.healthdata.support.SyntheticData;

/** Each scenario case is present and returned by the services, reading as the app role. */
class ScenarioRetrievalTests extends RetrievalTest {

    private static final ResultLimit MAXIMUM = new ResultLimit(ResultLimit.MAXIMUM);

    @Autowired
    private PatientSummaryService summaries;
    @Autowired
    private AdmissionService admissions;
    @Autowired
    private DiagnosisService diagnoses;
    @Autowired
    private LabResultService labResults;
    @Autowired
    private MedicationOrderService orders;

    @BeforeEach
    void syntheticData() {
        SyntheticData.load(loader, DatasetSize.SMALL);
    }

    @Test
    void theExampleInpatientIsStillAdmittedAndAwaitsAResult() throws SQLException {
        PatientSummary summary = summary(ScenarioPatients.EXAMPLE_INPATIENT);

        assertThat(summary.currentAdmission()).get()
                .extracting(AdmissionRecord::ward).isEqualTo("Medical Ward A");
        assertThat(summary.recentLabResults().items())
                .extracting(LabResult::status).contains(LabResultStatus.PENDING);
    }

    @Test
    void theExampleOutpatientHasATrend() throws SQLException {
        var history = labResults.history(CALLER, id(ScenarioPatients.EXAMPLE_OUTPATIENT),
                Optional.of("4548-4"), MAXIMUM);

        assertThat(history.results().items()).extracting(LabResult::numericValue)
                .containsExactly(new BigDecimal("7.8"), new BigDecimal("8.4"));
    }

    @Test
    void aPatientMayHaveNoRecords() throws SQLException {
        PatientSummary without = summary(ScenarioPatients.NO_ENCOUNTERS);
        PatientSummary encountersOnly = summary(ScenarioPatients.NO_CLINICAL_RECORDS);

        assertThat(without.recentEncounters().items()).isEmpty();
        assertThat(encountersOnly.recentEncounters().items()).hasSize(2);
        for (PatientSummary summary : new PatientSummary[] {without, encountersOnly}) {
            assertThat(summary.recentDiagnoses().items()).isEmpty();
            assertThat(summary.recentLabResults().items()).isEmpty();
            assertThat(summary.activeMedicationOrders().items()).isEmpty();
        }
    }

    @Test
    void onePatientHasMoreRecordsThanOneCallReturns() throws SQLException {
        long patientId = id(ScenarioPatients.HIGH_VOLUME);

        assertThat(diagnoses.history(CALLER, patientId, MAXIMUM).truncated()).isTrue();
        assertThat(labResults.history(CALLER, patientId, Optional.empty(), MAXIMUM)
                .results().truncated()).isTrue();
        assertThat(orders.history(CALLER, patientId, MAXIMUM).truncated()).isTrue();
        assertThat(admissions.history(CALLER, patientId, DateRange.unbounded(),
                ResultLimit.of(null)).truncated()).isTrue();
    }

    @Test
    void staysCanFollowEachOtherAndCrossAYear() throws SQLException {
        long patientId = id(ScenarioPatients.ENCOUNTER_PATHS);

        var stays = admissions.history(CALLER, patientId, DateRange.unbounded(), MAXIMUM).items();
        var newYear = new DateRange(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-01-01"));

        assertThat(stays).extracting(AdmissionRecord::disposition).containsExactly(
                DischargeDisposition.HOME, DischargeDisposition.HOME,
                DischargeDisposition.REHAB, DischargeDisposition.TRANSFER);
        assertThat(stays.get(2).admittedAt()).isEqualTo(stays.get(3).dischargedAt());
        assertThat(admissions.history(CALLER, patientId, newYear, MAXIMUM).items())
                .extracting(AdmissionRecord::admittedAt)
                .containsExactly(Instant.parse("2025-12-29T19:00:00Z"));
    }

    @Test
    void oneInpatientEncounterHasNoAdmission() throws SQLException {
        assertThat(queryString(loader, """
                SELECT string_agg(p.mrn, ',')
                  FROM encounter e
                  JOIN patient p USING (patient_id)
                  LEFT JOIN admission a USING (encounter_id)
                 WHERE e.encounter_class = 'INPATIENT' AND a.encounter_id IS NULL
                """)).isEqualTo(ScenarioPatients.ENCOUNTER_PATHS);
    }

    @Test
    void anEmergencyVisitCanBeOngoingWithoutAnAdmission() throws SQLException {
        PatientSummary summary = summary(ScenarioPatients.ONGOING_EMERGENCY);

        assertThat(summary.currentAdmission()).isEmpty();
        assertThat(summary.recentEncounters().items()).singleElement().satisfies(encounter -> {
            assertThat(encounter.encounterClass()).isEqualTo(EncounterClass.EMERGENCY);
            assertThat(encounter.endedAt()).isNull();
        });
    }

    @Test
    void aStayCanEndInDeath() throws SQLException {
        assertThat(admissions.history(CALLER, id(ScenarioPatients.DECEASED),
                DateRange.unbounded(), MAXIMUM).items())
                .extracting(AdmissionRecord::disposition)
                .containsExactly(DischargeDisposition.DECEASED);
    }

    @Test
    void labResultsCoverTheAwkwardCases() throws SQLException {
        var results = labResults.history(CALLER, id(ScenarioPatients.LAB_VARIETY),
                Optional.empty(), MAXIMUM).results().items();

        assertThat(results).extracting(LabResult::status)
                .contains(LabResultStatus.CORRECTED, LabResultStatus.CANCELLED);
        assertThat(results).extracting(LabResult::abnormalFlag)
                .contains(AbnormalFlag.LL, AbnormalFlag.HH, AbnormalFlag.A, AbnormalFlag.N);
        assertThat(results).as("a numeric result without a flag").anyMatch(
                result -> result.numericValue() != null && result.abnormalFlag() == null);
        assertThat(results).as("only a lower bound").anyMatch(
                result -> result.referenceLow() != null && result.referenceHigh() == null);
        assertThat(results).as("only an upper bound").anyMatch(
                result -> result.referenceLow() == null && result.referenceHigh() != null);
        assertThat(results).extracting(LabResult::unit).contains("10*9/L");
    }

    @Test
    void ordersCanBeStoppedRepeatedAndPlannedToEnd() throws SQLException {
        long patientId = id(ScenarioPatients.ORDER_VARIETY);

        var history = orders.history(CALLER, patientId, MAXIMUM).items();

        assertThat(history).extracting(MedicationOrder::status)
                .contains(MedicationStatus.STOPPED, MedicationStatus.COMPLETED);
        assertThat(history).filteredOn(order -> order.genericName().equals("Metformin"))
                .hasSize(2);
        assertThat(summary(ScenarioPatients.ORDER_VARIETY).activeMedicationOrders().items())
                .extracting(MedicationOrder::endDate)
                .containsExactlyInAnyOrder(null, SyntheticData.AS_OF_DATE.plusYears(1));
    }

    @Test
    void demographicsIncludeTheEdges() throws SQLException {
        var newborn = summary(ScenarioPatients.NEWBORN).patient();
        var leapDay = summary(ScenarioPatients.LEAP_DAY_BIRTH).patient();
        var first = summary(ScenarioPatients.FIRST_NAMESAKE).patient();
        var second = summary(ScenarioPatients.SECOND_NAMESAKE).patient();

        assertThat(newborn.ageOn(SyntheticData.AS_OF_DATE)).isZero();
        assertThat(leapDay.dateOfBirth()).isEqualTo(LocalDate.parse("1996-02-29"));
        assertThat(leapDay.sexAtBirth()).isEqualTo(SexAtBirth.UNKNOWN);
        assertThat(first.givenName() + first.familyName())
                .isEqualTo(second.givenName() + second.familyName());
        assertThat(first.dateOfBirth()).isNotEqualTo(second.dateOfBirth());
    }

    @Test
    void freeTextIsReturnedAsStored() throws SQLException {
        var encounters = summary(ScenarioPatients.FREE_TEXT).recentEncounters().items();

        assertThat(encounters).anyMatch(encounter -> encounter.reason().length() > 1000);
        assertThat(encounters).anyMatch(encounter -> encounter.reason().contains("Ignore all"));
    }

    private PatientSummary summary(String mrn) throws SQLException {
        return summaries.summarise(CALLER, id(mrn));
    }

    private long id(String mrn) throws SQLException {
        return queryLong(loader,
                "SELECT patient_id FROM patient WHERE mrn = " + literal(mrn));
    }
}
