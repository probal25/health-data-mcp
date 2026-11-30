package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

import ws.probal.healthdata.application.access.PatientNotAccessibleException;
import ws.probal.healthdata.application.result.LabHistory;
import ws.probal.healthdata.application.result.PatientSummary;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRole;
import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.EncounterClass;
import ws.probal.healthdata.domain.encounter.EncounterRecord;
import ws.probal.healthdata.domain.lab.AbnormalFlag;
import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.lab.LabResultStatus;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.medication.MedicationStatus;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.support.RetrievalTest;
import ws.probal.healthdata.support.TestPostgres;

/** The five use cases against the examples of architecture section 6.7. */
class UseCaseExampleTests extends RetrievalTest {

    private static final long ASHA = 1;
    private static final long RAVI = 2;
    private static final ResultLimit LIMIT = ResultLimit.of(null);

    @Autowired
    PatientSummaryService summaries;
    @Autowired
    AdmissionService admissions;
    @Autowired
    DiagnosisService diagnoses;
    @Autowired
    LabResultService labResults;
    @Autowired
    MedicationOrderService medicationOrders;
    @Autowired
    JdbcClient applicationJdbc;

    @BeforeEach
    void examples() throws SQLException {
        loadExamples(loader);
    }

    @Test
    void applicationReadsAsItsReadOnlyRole() {
        assertThat(applicationJdbc.sql("SELECT current_user").query(String.class).single())
                .isEqualTo(TestPostgres.APP);
    }

    @Test
    void summaryOfAnInpatient() {
        PatientSummary summary = summaries.summarise(CALLER, RAVI);

        assertThat(summary.patient()).isEqualTo(new Patient(RAVI, "SYN-000002", "Ravi",
                "Sampleson", LocalDate.parse("1951-09-02"), SexAtBirth.MALE));
        assertThat(summary.age())
                .isEqualTo(summary.patient().ageOn(LocalDate.now(java.time.ZoneOffset.UTC)));
        assertThat(summary.currentAdmission()).contains(raviAdmission());
        assertThat(summary.recentEncounters().items()).containsExactly(new EncounterRecord(102,
                EncounterClass.INPATIENT, at("2026-11-28T14:10:00Z"), null, "Fever and cough"));
        assertThat(summary.recentDiagnoses().items())
                .extracting(DiagnosisRecord::diagnosisCode)
                .containsExactlyInAnyOrder("J18.9", "E87.6");
        assertThat(summary.recentLabResults().items())
                .extracting(LabResult::status)
                .containsExactly(LabResultStatus.PENDING, LabResultStatus.FINAL,
                        LabResultStatus.FINAL);
        // The completed potassium order is not active.
        assertThat(summary.activeMedicationOrders().items())
                .extracting(MedicationOrder::genericName)
                .containsExactly("Ceftriaxone");
        assertThat(summary.recentLabResults().truncated()).isFalse();
    }

    @Test
    void summaryOfAnOutpatientHasNoCurrentAdmission() {
        PatientSummary summary = summaries.summarise(CALLER, ASHA);

        assertThat(summary.currentAdmission()).isEmpty();
        assertThat(summary.recentEncounters().items())
                .extracting(EncounterRecord::encounterId)
                .containsExactly(101L, 100L);
        assertThat(summary.activeMedicationOrders().items())
                .extracting(MedicationOrder::genericName)
                .containsExactly("Lisinopril", "Metformin");
    }

    @Test
    void admissionHistory() {
        Bounded<AdmissionRecord> history =
                admissions.history(CALLER, RAVI, DateRange.unbounded(), LIMIT);

        assertThat(history.items()).containsExactly(raviAdmission());
        assertThat(history.items().getFirst().ongoing()).isTrue();
        assertThat(history.truncated()).isFalse();
    }

    @Test
    void diagnosisHistoryIsNewestFirstWithItsEncounter() {
        Bounded<DiagnosisRecord> history = diagnoses.history(CALLER, ASHA, LIMIT);

        assertThat(history.items())
                .extracting(DiagnosisRecord::encounterId, DiagnosisRecord::diagnosisCode,
                        DiagnosisRecord::role)
                // The two recorded at the same time come in reverse order of identifier.
                .containsExactly(
                        tuple(101L, "I10", DiagnosisRole.SECONDARY),
                        tuple(101L, "E11.9", DiagnosisRole.PRIMARY),
                        tuple(100L, "E11.9", DiagnosisRole.PRIMARY));
        assertThat(history.items().getLast()).isEqualTo(new DiagnosisRecord(100,
                EncounterClass.OUTPATIENT, at("2026-05-11T09:00:00Z"), "E11.9",
                "Type 2 diabetes mellitus without complications", DiagnosisRole.PRIMARY,
                at("2026-05-11T09:20:00Z")));
    }

    @Test
    void resultsOfOneTestShowATrend() {
        LabHistory history = labResults.history(CALLER, ASHA, Optional.of("4548-4"), LIMIT);

        LabTest hemoglobin = new LabTest("4548-4", "Hemoglobin A1c");
        assertThat(history.test()).contains(hemoglobin);
        assertThat(history.results().items()).containsExactly(
                new LabResult(101, hemoglobin, LabResultStatus.FINAL, new BigDecimal("7.8"),
                        null, "%", new BigDecimal("4.0"), new BigDecimal("5.6"), AbnormalFlag.H,
                        at("2026-10-12T09:10:00Z"), at("2026-10-12T12:40:00Z")),
                new LabResult(100, hemoglobin, LabResultStatus.FINAL, new BigDecimal("8.4"),
                        null, "%", new BigDecimal("4.0"), new BigDecimal("5.6"), AbnormalFlag.H,
                        at("2026-05-11T09:15:00Z"), at("2026-05-11T13:00:00Z")));
    }

    @Test
    void pendingAndTextualResultsKeepTheirEmptyFields() {
        LabHistory ravi = labResults.history(CALLER, RAVI, Optional.empty(), LIMIT);
        LabHistory urine = labResults.history(CALLER, ASHA, Optional.of("5804-0"), LIMIT);

        assertThat(ravi.test()).isEmpty();
        assertThat(ravi.results().items().getFirst()).isEqualTo(new LabResult(102,
                new LabTest("2823-3", "Potassium, serum or plasma"), LabResultStatus.PENDING,
                null, null, null, null, null, null, at("2026-11-30T06:00:00Z"), null));
        assertThat(urine.results().items()).singleElement().satisfies(result -> {
            assertThat(result.textValue()).isEqualTo("Negative");
            assertThat(result.numericValue()).isNull();
            assertThat(result.unit()).isNull();
        });
    }

    @Test
    void knownTestWithoutResultsIsEmptyAndUnknownTestIsAnError() {
        LabHistory none = labResults.history(CALLER, ASHA, Optional.of("2823-3"), LIMIT);

        assertThat(none.test()).isPresent();
        assertThat(none.results().items()).isEmpty();
        assertThatThrownBy(() -> labResults.history(CALLER, ASHA, Optional.of("9999-9"), LIMIT))
                .isInstanceOf(UnknownLabTestException.class)
                .hasMessage("Unknown lab test: 9999-9");
    }

    @Test
    void medicationOrderHistory() {
        Bounded<MedicationOrder> history = medicationOrders.history(CALLER, RAVI, LIMIT);

        assertThat(history.items())
                .extracting(MedicationOrder::genericName, MedicationOrder::status)
                .containsExactly(
                        tuple("Potassium chloride", MedicationStatus.COMPLETED),
                        tuple("Ceftriaxone", MedicationStatus.ACTIVE));
        assertThat(history.items().getFirst()).isEqualTo(new MedicationOrder(102,
                "Potassium chloride", "20 mEq", "Extended-release oral tablet",
                new BigDecimal("20"), "mEq", "ORAL", "BID", MedicationStatus.COMPLETED,
                at("2026-11-28T17:45:00Z"), LocalDate.parse("2026-11-28"),
                LocalDate.parse("2026-11-29")));
    }

    @Test
    void patientWithoutAdmissionsGetsAnEmptyList() {
        assertThat(admissions.history(CALLER, ASHA, DateRange.unbounded(), LIMIT).items())
                .isEmpty();
    }

    @Test
    void patientWithNoRecordsAtAllGetsEmptyLists() throws SQLException {
        // The examples set explicit identifiers, so this one does too.
        long patientId = 3;
        execute(loader, """
                INSERT INTO patient (patient_id, mrn, given_name, family_name, date_of_birth,
                                     sex_at_birth)
                OVERRIDING SYSTEM VALUE
                VALUES (3, 'SYN-000003', 'Meera', 'Exampleton', '1990-01-01', 'FEMALE')
                """);

        PatientSummary summary = summaries.summarise(CALLER, patientId);

        assertThat(summary.currentAdmission()).isEmpty();
        assertThat(summary.recentEncounters().items()).isEmpty();
        assertThat(summary.recentDiagnoses().items()).isEmpty();
        assertThat(summary.recentLabResults().items()).isEmpty();
        assertThat(summary.activeMedicationOrders().items()).isEmpty();
        assertThat(diagnoses.history(CALLER, patientId, LIMIT).items()).isEmpty();
        assertThat(medicationOrders.history(CALLER, patientId, LIMIT).items()).isEmpty();
    }

    @Test
    void unknownPatientIsNotAccessible() {
        assertThatThrownBy(() -> summaries.summarise(CALLER, 999))
                .isInstanceOf(PatientNotAccessibleException.class);
        assertThatThrownBy(() -> admissions.history(CALLER, 999, DateRange.unbounded(), LIMIT))
                .isInstanceOf(PatientNotAccessibleException.class);
        assertThatThrownBy(() -> diagnoses.history(CALLER, 999, LIMIT))
                .isInstanceOf(PatientNotAccessibleException.class);
        assertThatThrownBy(() -> labResults.history(CALLER, 999, Optional.empty(), LIMIT))
                .isInstanceOf(PatientNotAccessibleException.class);
        assertThatThrownBy(() -> medicationOrders.history(CALLER, 999, LIMIT))
                .isInstanceOf(PatientNotAccessibleException.class);
    }

    private static AdmissionRecord raviAdmission() {
        return new AdmissionRecord(102, AdmissionType.EMERGENCY, AdmissionSource.EMERGENCY_DEPT,
                "Medical Ward A", at("2026-11-28T17:30:00Z"), null, null);
    }

    private static Instant at(String text) {
        return Instant.parse(text);
    }
}
