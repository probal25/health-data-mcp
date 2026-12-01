package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.BiPredicate;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import ws.probal.healthdata.application.access.AccessPolicy;
import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientAccess;
import ws.probal.healthdata.application.access.PatientNotAccessibleException;
import ws.probal.healthdata.application.repository.AccessAuditRepository;
import ws.probal.healthdata.application.repository.AdmissionRepository;
import ws.probal.healthdata.application.repository.DiagnosisRepository;
import ws.probal.healthdata.application.repository.EncounterRepository;
import ws.probal.healthdata.application.repository.LabResultRepository;
import ws.probal.healthdata.application.repository.MedicationOrderRepository;
import ws.probal.healthdata.application.repository.PatientRepository;
import ws.probal.healthdata.domain.access.AccessEvent;
import ws.probal.healthdata.domain.access.AccessOutcome;
import ws.probal.healthdata.domain.access.Operation;
import ws.probal.healthdata.domain.access.ReadScope;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.InvalidRequestException;
import ws.probal.healthdata.domain.query.ResultLimit;

/** Every use case must pass the access check before it reads anything. No database. */
class AccessControlTests {

    private static final Caller CALLER = Caller.forNewRequest("someone");
    private static final ResultLimit LIMIT = ResultLimit.of(null);

    private final PatientRepository patients = mock();
    private final EncounterRepository encounters = mock();
    private final AdmissionRepository admissions = mock();
    private final DiagnosisRepository diagnoses = mock();
    private final LabResultRepository labResults = mock();
    private final MedicationOrderRepository orders = mock();
    private final AccessAuditRepository audit = mock();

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
                        test.orders, Clock.systemUTC(), mock()).summarise(CALLER, id)),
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

    /** A policy that decides with the given rule and searches only that caller's patients. */
    private static AccessPolicy policy(BiPredicate<Caller, Long> mayRead) {
        return new AccessPolicy() {
            @Override
            public boolean mayReadPatient(Caller caller, long patientId) {
                return mayRead.test(caller, patientId);
            }

            @Override
            public ReadScope searchScope(Caller caller) {
                return new ReadScope.AssignedTo(caller.id());
            }
        };
    }

    private PatientAccess access(BiPredicate<Caller, Long> mayRead) {
        return new PatientAccess(policy(mayRead), patients, audit);
    }

    private static AccessEvent event(Operation operation, OptionalLong patientId,
            AccessOutcome outcome) {
        return new AccessEvent(CALLER.id(), operation, patientId, outcome, CALLER.requestId());
    }

    @Test
    void searchAsksOnlyForPatientsInTheScopeOfTheCallerAndRecordsThem() {
        ReadScope scope = new ReadScope.AssignedTo(CALLER.id());
        Bounded<Patient> matches = new Bounded<>(List.of(patient(7), patient(8)), true);
        when(patients.findByFamilyNameAndBirthDate("Testpatient", BORN, scope,
                PatientSearchService.SEARCH_LIMIT)).thenReturn(matches);
        PatientAccess access = access((caller, id) -> true);

        Bounded<Patient> found = new PatientSearchService(access, patients).search(CALLER,
                Optional.empty(), Optional.of("Testpatient"), Optional.of(BORN));

        assertThat(found).isEqualTo(matches);
        verify(audit).record(List.of(
                event(Operation.SEARCH_PATIENTS, OptionalLong.of(7), AccessOutcome.ALLOWED),
                event(Operation.SEARCH_PATIENTS, OptionalLong.of(8), AccessOutcome.ALLOWED)));
    }

    @Test
    void aSearchThatShowsNobodyIsRecordedWithoutAPatient() {
        when(patients.findByMrn("SYN-000007", new ReadScope.AssignedTo(CALLER.id())))
                .thenReturn(Optional.empty());

        Bounded<Patient> found = new PatientSearchService(access((caller, id) -> false), patients)
                .search(CALLER, Optional.of("SYN-000007"), Optional.empty(), Optional.empty());

        assertThat(found).isEqualTo(new Bounded<>(List.of(), false));
        verify(audit).record(List.of(event(Operation.SEARCH_PATIENTS, OptionalLong.empty(),
                AccessOutcome.NO_MATCH)));
    }

    @Test
    void eachDecisionIsRecordedOnce() {
        when(patients.findById(7)).thenReturn(Optional.of(patient(7)));
        when(patients.findById(9)).thenReturn(Optional.empty());
        PatientAccess access = access((caller, id) -> id != 8);

        access.require(CALLER, Operation.LAB_RESULTS, 7);
        catchThrowable(() -> access.require(CALLER, Operation.LAB_RESULTS, 8));
        catchThrowable(() -> access.require(CALLER, Operation.LAB_RESULTS, 9));

        verify(audit).record(List.of(
                event(Operation.LAB_RESULTS, OptionalLong.of(7), AccessOutcome.ALLOWED)));
        verify(audit).record(List.of(
                event(Operation.LAB_RESULTS, OptionalLong.of(8), AccessOutcome.DENIED)));
        verify(audit).record(List.of(
                event(Operation.LAB_RESULTS, OptionalLong.of(9), AccessOutcome.NOT_FOUND)));
        verifyNoMoreInteractions(audit);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("useCases")
    void nothingIsReadWhenTheAccessCannotBeRecorded(String name, UseCase useCase) {
        when(patients.findById(1)).thenReturn(Optional.of(patient(1)));
        doThrow(new IllegalStateException("audit unavailable")).when(audit).record(anyList());

        assertThatThrownBy(() -> useCase.run(this, access((caller, id) -> true), 1))
                .hasMessage("audit unavailable");

        verifyNoInteractions(encounters, admissions, diagnoses, labResults, orders);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("useCases")
    void refusedCallerReadsNothing(String name, UseCase useCase) {
        PatientAccess access = access((caller, id) -> false);

        assertThatThrownBy(() -> useCase.run(this, access, 1))
                .isInstanceOf(PatientNotAccessibleException.class);

        verifyNoInteractions(patients, encounters, admissions, diagnoses, labResults, orders);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("useCases")
    void unknownPatientReadsNoClinicalData(String name, UseCase useCase) {
        when(patients.findById(anyLong())).thenReturn(Optional.empty());
        PatientAccess access = access((caller, id) -> true);

        assertThatThrownBy(() -> useCase.run(this, access, 999))
                .isInstanceOf(PatientNotAccessibleException.class);

        verifyNoInteractions(encounters, admissions, diagnoses, labResults, orders);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("useCases")
    void nonPositivePatientIdIsInvalid(String name, UseCase useCase) {
        PatientAccess access = access((caller, id) -> true);

        assertThatThrownBy(() -> useCase.run(this, access, 0))
                .isInstanceOf(InvalidRequestException.class);

        verifyNoInteractions(patients, encounters, admissions, diagnoses, labResults, orders);
    }

    @Test
    void refusedAndUnknownPatientsLookTheSame() {
        when(patients.findById(anyLong())).thenReturn(Optional.empty());

        Throwable refused = catchThrowable(
                () -> access((caller, id) -> false).require(CALLER, Operation.LAB_RESULTS, 1));
        Throwable unknown = catchThrowable(
                () -> access((caller, id) -> true).require(CALLER, Operation.LAB_RESULTS, 999));

        assertThat(unknown).hasSameClassAs(refused).hasMessage(refused.getMessage());
        assertThat(refused.getCause()).isNull();
        assertThat(unknown.getCause()).isNull();
    }

    @Test
    void policyDecidesPerCallerAndPatient() {
        Patient patient = patient(7);
        when(patients.findById(7)).thenReturn(Optional.of(patient));
        PatientAccess access = access((caller, id) -> caller.equals(CALLER) && id == 7);

        assertThat(access.require(CALLER, Operation.LAB_RESULTS, 7)).isEqualTo(patient);
        assertThatThrownBy(() -> access.require(Caller.forNewRequest("other"),
                Operation.LAB_RESULTS, 7))
                .isInstanceOf(PatientNotAccessibleException.class);
        verify(patients).findById(7);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "4548", "4548-", "-4", "4548-44", "12345678-1",
            "4548-4 ", "A1c", "4548-4' OR '1'='1"})
    void malformedTestTypeIsInvalidAndNotRepeated(String testType) {
        LabResultService service = new LabResultService(
                access((caller, id) -> true), labResults);

        assertThatThrownBy(() -> service.history(CALLER, 1, Optional.of(testType), LIMIT))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("testType must be a LOINC code such as 4548-4");

        verifyNoInteractions(patients, labResults);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " "})
    void callerNeedsAnIdentifier(String id) {
        assertThatThrownBy(() -> Caller.forNewRequest(id)).isInstanceOf(IllegalArgumentException.class);
    }
}
