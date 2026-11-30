package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;

import ws.probal.healthdata.application.result.PatientSummary;
import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;
import ws.probal.healthdata.domain.encounter.EncounterRecord;
import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.support.RetrievalTest;

/** Limits, ordering ties and date boundaries, on data built for each test. */
class RetrievalBoundaryTests extends RetrievalTest {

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

    long patientId;
    long labTestId;
    long drugId;

    @BeforeEach
    void catalogAndPatient() throws SQLException {
        patientId = patient().insertReturning(loader, "patient_id");
        diagnosisCode().insert(loader);
        labTestId = labTest().insertReturning(loader, "lab_test_id");
        drugId = drug().insertReturning(loader, "drug_id");
    }

    /** One encounter with one diagnosis, result and order, all on the given day of May. */
    private long visit(long owner, int day) throws SQLException {
        String date = "2026-05-%02d".formatted(day);
        long encounterId = encounter(owner)
                .with("started_at", literal(date + " 09:00Z"))
                .insertReturning(loader, "encounter_id");
        diagnosis(encounterId).with("recorded_at", literal(date + " 09:20Z")).insert(loader);
        labResult(encounterId, labTestId)
                .with("collected_at", literal(date + " 09:15Z"))
                .with("resulted_at", literal(date + " 13:00Z"))
                .insert(loader);
        medication(encounterId, drugId).with("ordered_at", literal(date + " 09:25Z"))
                .insert(loader);
        return encounterId;
    }

    /** A discharged stay, written in one transaction as the admission rules require. */
    private long stay(long owner, String admittedAt, String dischargedAt) throws SQLException {
        loader.setAutoCommit(false);
        long encounterId = inpatientEncounter(owner, admittedAt, dischargedAt)
                .insertReturning(loader, "encounter_id");
        var admission = admission(encounterId).with("admitted_at", literal(admittedAt));
        if (dischargedAt != null) {
            admission.with("discharged_at", literal(dischargedAt))
                    .with("discharge_disposition", "'HOME'");
        }
        admission.insert(loader);
        loader.commit();
        loader.setAutoCommit(true);
        return encounterId;
    }

    @ParameterizedTest
    @CsvSource({"2, false", "3, false", "4, true"})
    void everyHistoryIsCutAtItsLimit(int records, boolean truncated) throws SQLException {
        for (int day = 1; day <= records; day++) {
            visit(patientId, day);
        }
        ResultLimit limit = new ResultLimit(3);
        int listed = Math.min(records, 3);

        List<Bounded<?>> histories = List.of(
                diagnoses.history(CALLER, patientId, limit),
                labResults.history(CALLER, patientId, Optional.empty(), limit).results(),
                labResults.history(CALLER, patientId, Optional.of("4548-4"), limit).results(),
                medicationOrders.history(CALLER, patientId, limit));

        assertThat(histories).allSatisfy(history -> {
            assertThat(history.items()).hasSize(listed);
            assertThat(history.truncated()).isEqualTo(truncated);
        });
    }

    @ParameterizedTest
    @CsvSource({"3, false", "4, true"})
    void admissionHistoryIsCutAtItsLimit(int stays, boolean truncated) throws SQLException {
        for (int day = 1; day <= stays; day++) {
            stay(patientId, "2026-05-%02d 09:00Z".formatted(day),
                    "2026-05-%02d 17:00Z".formatted(day));
        }

        Bounded<AdmissionRecord> history = admissions.history(CALLER, patientId,
                DateRange.unbounded(), new ResultLimit(3));

        assertThat(history.items()).hasSize(3);
        assertThat(history.truncated()).isEqualTo(truncated);
        assertThat(history.items().getFirst().admittedAt())
                .isEqualTo(Instant.parse("2026-05-%02dT09:00:00Z".formatted(stays)));
    }

    @ParameterizedTest
    @CsvSource({"5, false", "6, true"})
    void summarySectionsHoldFiveNewestRecords(int visits, boolean truncated) throws SQLException {
        List<Long> newestFirst = new ArrayList<>();
        for (int day = 1; day <= visits; day++) {
            newestFirst.addFirst(visit(patientId, day));
        }
        List<Long> expected = newestFirst.subList(0, 5);

        PatientSummary summary = summaries.summarise(CALLER, patientId);

        assertThat(summary.recentEncounters().items())
                .extracting(EncounterRecord::encounterId).isEqualTo(expected);
        assertThat(summary.recentDiagnoses().items())
                .extracting(record -> record.encounterId()).isEqualTo(expected);
        assertThat(summary.recentLabResults().items())
                .extracting(record -> record.encounterId()).isEqualTo(expected);
        assertThat(summary.activeMedicationOrders().items())
                .extracting(MedicationOrder::encounterId).isEqualTo(expected);
        assertThat(List.of(summary.recentEncounters(), summary.recentDiagnoses(),
                summary.recentLabResults(), summary.activeMedicationOrders()))
                .allSatisfy(section -> assertThat(section.truncated()).isEqualTo(truncated));
    }

    @Test
    void equalTimesAreOrderedByIdentifier() throws SQLException {
        long first = visit(patientId, 1);
        long second = visit(patientId, 1);
        List<Long> expected = List.of(second, first);
        ResultLimit limit = ResultLimit.of(null);

        assertThat(summaries.summarise(CALLER, patientId).recentEncounters().items())
                .extracting(EncounterRecord::encounterId).isEqualTo(expected);
        assertThat(diagnoses.history(CALLER, patientId, limit).items())
                .extracting(record -> record.encounterId()).isEqualTo(expected);
        assertThat(labResults.history(CALLER, patientId, Optional.empty(), limit).results()
                .items()).extracting(record -> record.encounterId()).isEqualTo(expected);
        assertThat(medicationOrders.history(CALLER, patientId, limit).items())
                .extracting(MedicationOrder::encounterId).isEqualTo(expected);
    }

    @Test
    void recordsOfAnotherPatientNeverAppear() throws SQLException {
        long other = patient().with("mrn", "'SYN-000002'").insertReturning(loader, "patient_id");
        long own = visit(patientId, 1);
        visit(other, 2);
        stay(other, "2026-06-01 09:00Z", null);
        ResultLimit limit = ResultLimit.of(null);

        PatientSummary summary = summaries.summarise(CALLER, patientId);

        assertThat(summary.currentAdmission()).isEmpty();
        assertThat(summary.recentEncounters().items())
                .extracting(EncounterRecord::encounterId).containsExactly(own);
        assertThat(admissions.history(CALLER, patientId, DateRange.unbounded(), limit).items())
                .isEmpty();
        assertThat(diagnoses.history(CALLER, patientId, limit).items())
                .extracting(record -> record.encounterId()).containsExactly(own);
        assertThat(labResults.history(CALLER, patientId, Optional.empty(), limit).results()
                .items()).extracting(record -> record.encounterId()).containsExactly(own);
        assertThat(labResults.history(CALLER, patientId, Optional.of("4548-4"), limit).results()
                .items()).extracting(record -> record.encounterId()).containsExactly(own);
        assertThat(medicationOrders.history(CALLER, patientId, limit).items())
                .extracting(MedicationOrder::encounterId).containsExactly(own);
    }

    @ParameterizedTest(name = "from {0} to {1}: {2}")
    @CsvSource(nullValues = "-", value = {
            // The stay runs from 10 May 12:00 to 20 May 00:00 UTC.
            "-,          -,          true",
            "2026-05-12, 2026-05-15, true",
            "2026-05-01, 2026-05-31, true",
            "2026-05-01, 2026-05-10, true",
            "2026-05-01, 2026-05-09, false",
            "-,          2026-05-10, true",
            "-,          2026-05-09, false",
            "2026-05-19, 2026-05-31, true",
            "2026-05-20, 2026-05-31, true",
            "2026-05-21, 2026-05-31, false",
            "2026-05-20, -,          true",
            "2026-05-21, -,          false"})
    void rangeMatchesOverlappingStays(LocalDate from, LocalDate to, boolean matches)
            throws SQLException {
        stay(patientId, "2026-05-10 12:00Z", "2026-05-20 00:00Z");

        Bounded<AdmissionRecord> history = admissions.history(CALLER, patientId,
                new DateRange(from, to), ResultLimit.of(null));

        assertThat(history.items()).hasSize(matches ? 1 : 0);
    }

    @ParameterizedTest(name = "from {0} to {1}: {2}")
    @CsvSource(nullValues = "-", value = {
            // The stay began on 10 May and has not ended.
            "2026-05-01, 2026-05-09, false",
            "2026-05-01, 2026-05-10, true",
            "2030-01-01, 2030-01-31, true",
            "2030-01-01, -,          true"})
    void ongoingStayOverlapsEveryLaterRange(LocalDate from, LocalDate to, boolean matches)
            throws SQLException {
        stay(patientId, "2026-05-10 12:00Z", null);

        Bounded<AdmissionRecord> history = admissions.history(CALLER, patientId,
                new DateRange(from, to), ResultLimit.of(null));

        assertThat(history.items()).hasSize(matches ? 1 : 0);
    }

    @Test
    void dischargedStayIsReturnedWithItsOutcomeAndIsNotCurrent() throws SQLException {
        stay(patientId, "2026-05-10 12:00Z", "2026-05-20 10:00Z");

        AdmissionRecord record = admissions.history(CALLER, patientId, DateRange.unbounded(),
                ResultLimit.of(null)).items().getFirst();

        assertThat(record.ongoing()).isFalse();
        assertThat(record.dischargedAt()).isEqualTo(Instant.parse("2026-05-20T10:00:00Z"));
        assertThat(record.disposition()).isEqualTo(DischargeDisposition.HOME);
        assertThat(summaries.summarise(CALLER, patientId).currentAdmission()).isEmpty();
    }
}
