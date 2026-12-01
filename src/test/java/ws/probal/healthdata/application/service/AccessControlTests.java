package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.access.PatientNotAccessibleException;
import ws.probal.healthdata.application.repository.AdmissionRepository;
import ws.probal.healthdata.application.repository.DiagnosisRepository;
import ws.probal.healthdata.application.repository.EncounterRepository;
import ws.probal.healthdata.application.repository.LabResultRepository;
import ws.probal.healthdata.application.repository.MedicationOrderRepository;
import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.InvalidRequestException;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Every use case must pass the access check before it reads anything. No database. */
class AccessControlTests {

    private static final Caller CALLER = new Caller("someone");
    private static final ResultLimit LIMIT = ResultLimit.of(null);

    private final PatientRepository patients = mock();
    private final EncounterRepository encounters = mock();
    private final AdmissionRepository admissions = mock();
    private final DiagnosisRepository diagnoses = mock();
    private final LabResultRepository labResults = mock();
    private final MedicationOrderRepository orders = mock();

    private static final LocalDate BORN = LocalDate.parse("1968-03-14");

    private static Patient patient(long id) {
        return new Patient(id, "SYN-00000" + id, "Asha", "Testpatient", BORN, SexAtBirth.FEMALE);
    }

    @FunctionalInterface
    interface UseCase {
        void run(AccessControlTests test, PatientAccess access, long patientId);
    }

    static Stream<Arguments> useCases() {
        return Stream.of(
                useCase("patient summary", (test, access, id) -> new PatientSummaryService(access,
                        test.encounters, test.admissions, test.diagnoses, test.labResults,
                        test.orders, Clock.systemUTC()).summarise(CALLER, id)),
                useCase("admission history", (test, access, id) -> new AdmissionService(access,
                        test.admissions).history(CALLER, id, DateRange.unbounded(), LIMIT)),
                useCase("diagnosis history", (test, access, id) -> new DiagnosisService(access,
                        test.diagnoses).history(CALLER, id, LIMIT)),
                useCase("lab results", (test, access, id) -> new LabResultService(access,
                        test.labResults).history(CALLER, id, Optional.empty(), LIMIT)),
                useCase("results of one test", (test, access, id) -> new LabResultService(access,
                        test.labResults).history(CALLER, id, Optional.of("4548-4"), LIMIT)),
                useCase("medication orders", (test, access, id) -> new MedicationOrderService(
                        access, test.orders).history(CALLER, id, LIMIT)));
    }

    private static Arguments useCase(String name, UseCase useCase) {
        return Arguments.of(name, useCase);
    }

    @Test
    void searchLeavesOutPatientsTheCallerMayNotRead() {
        when(patients.findByFamilyNameAndBirthDate("Testpatient", BORN,
                PatientSearchService.SEARCH_LIMIT))
                .thenReturn(new Bounded<>(List.of(patient(7), patient(8)), true));
        PatientAccess access = new PatientAccess((caller, id) -> id == 8, patients);

        Bounded<Patient> found = new PatientSearchService(access, patients).search(CALLER,
                Optional.empty(), Optional.of("Testpatient"), Optional.of(BORN));

        assertThat(found).isEqualTo(new Bounded<>(List.of(patient(8)), true));
    }

    @Test
    void aRefusedMatchLooksLikeNoMatch() {
        when(patients.findByMrn("SYN-000007")).thenReturn(Optional.of(patient(7)));
        when(patients.findByFamilyNameAndBirthDate("Testpatient", BORN,
                PatientSearchService.SEARCH_LIMIT))
                .thenReturn(new Bounded<>(List.of(patient(7)), true));
        PatientSearchService search = new PatientSearchService(
                new PatientAccess((caller, id) -> false, patients), patients);
        Bounded<Patient> nothing = new Bounded<>(List.of(), false);

        assertThat(search.search(CALLER, Optional.of("SYN-000007"), Optional.empty(),
                Optional.empty())).isEqualTo(nothing);
        assertThat(search.search(CALLER, Optional.empty(), Optional.of("Testpatient"),
                Optional.of(BORN))).isEqualTo(nothing);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("useCases")
    void refusedCallerReadsNothing(String name, UseCase useCase) {
        PatientAccess access = new PatientAccess((caller, id) -> false, patients);

        assertThatThrownBy(() -> useCase.run(this, access, 1))
                .isInstanceOf(PatientNotAccessibleException.class);

        verifyNoInteractions(patients, encounters, admissions, diagnoses, labResults, orders);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("useCases")
    void unknownPatientReadsNoClinicalData(String name, UseCase useCase) {
        when(patients.findById(anyLong())).thenReturn(Optional.empty());
        PatientAccess access = new PatientAccess((caller, id) -> true, patients);

        assertThatThrownBy(() -> useCase.run(this, access, 999))
                .isInstanceOf(PatientNotAccessibleException.class);

        verifyNoInteractions(encounters, admissions, diagnoses, labResults, orders);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("useCases")
    void nonPositivePatientIdIsInvalid(String name, UseCase useCase) {
        PatientAccess access = new PatientAccess((caller, id) -> true, patients);

        assertThatThrownBy(() -> useCase.run(this, access, 0))
                .isInstanceOf(InvalidRequestException.class);

        verifyNoInteractions(patients, encounters, admissions, diagnoses, labResults, orders);
    }

    @Test
    void refusedAndUnknownPatientsLookTheSame() {
        when(patients.findById(anyLong())).thenReturn(Optional.empty());

        Throwable refused = catchThrowable(
                () -> new PatientAccess((caller, id) -> false, patients).require(CALLER, 1));
        Throwable unknown = catchThrowable(
                () -> new PatientAccess((caller, id) -> true, patients).require(CALLER, 999));

        assertThat(unknown).hasSameClassAs(refused).hasMessage(refused.getMessage());
        assertThat(refused.getCause()).isNull();
        assertThat(unknown.getCause()).isNull();
    }

    @Test
    void policyDecidesPerCallerAndPatient() {
        Patient patient = patient(7);
        when(patients.findById(7)).thenReturn(Optional.of(patient));
        PatientAccess access = new PatientAccess(
                (caller, id) -> caller.equals(CALLER) && id == 7, patients);

        assertThat(access.require(CALLER, 7)).isEqualTo(patient);
        assertThatThrownBy(() -> access.require(new Caller("other"), 7))
                .isInstanceOf(PatientNotAccessibleException.class);
        verify(patients).findById(7);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "4548", "4548-", "-4", "4548-44", "12345678-1",
            "4548-4 ", "A1c", "4548-4' OR '1'='1"})
    void malformedTestTypeIsInvalidAndNotRepeated(String testType) {
        LabResultService service = new LabResultService(
                new PatientAccess((caller, id) -> true, patients), labResults);

        assertThatThrownBy(() -> service.history(CALLER, 1, Optional.of(testType), LIMIT))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("testType must be a LOINC code such as 4548-4");

        verifyNoInteractions(patients, labResults);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void callerNeedsAnIdentifier(String id) {
        assertThatThrownBy(() -> new Caller(id)).isInstanceOf(IllegalArgumentException.class);
    }
}
