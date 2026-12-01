package ws.probal.healthdata.mcp.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.access.PatientNotAccessibleException;
import ws.probal.healthdata.application.result.PatientSummary;
import ws.probal.healthdata.application.service.AdmissionService;
import ws.probal.healthdata.application.service.DiagnosisService;
import ws.probal.healthdata.application.service.LabTestCatalogService;
import ws.probal.healthdata.application.service.MedicationOrderService;
import ws.probal.healthdata.application.service.PatientSearchService;
import ws.probal.healthdata.application.service.PatientSummaryService;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRole;
import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.EncounterClass;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.medication.MedicationStatus;
import ws.probal.healthdata.domain.patient.Patient;
import ws.probal.healthdata.domain.patient.SexAtBirth;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.mcp.error.ToolErrorBoundary;
import ws.probal.healthdata.mcp.error.ToolFailure;
import ws.probal.healthdata.mcp.input.ToolCaller;
import ws.probal.healthdata.mcp.response.AdmissionEntry;
import ws.probal.healthdata.mcp.response.DiagnosisEntry;
import ws.probal.healthdata.mcp.response.DiagnosisHistoryResponse;
import ws.probal.healthdata.mcp.response.LabResultsResponse;
import ws.probal.healthdata.mcp.response.LabTestInfo;
import ws.probal.healthdata.mcp.response.MedicationHistoryResponse;
import ws.probal.healthdata.mcp.response.MedicationOrderEntry;
import ws.probal.healthdata.mcp.response.PatientInfo;
import ws.probal.healthdata.mcp.response.PatientSummaryResponse;

/** Argument mapping, response shapes and errors of the tools, with substitute services. */
class ClinicalToolTests {

    private static final Instant TIME = Instant.parse("2026-11-28T14:40:00Z");
    private static final LocalDate DAY = LocalDate.parse("2026-11-28");
    private static final Patient PATIENT = new Patient(1, "SYN-000001", "Asha", "Testpatient",
            LocalDate.parse("1968-03-14"), SexAtBirth.FEMALE);

    private final ToolCaller caller = oneRequest();
    private final ToolErrorBoundary errors = new ToolErrorBoundary();

    /** A real caller is new for every call, so substitutes get one fixed request. */
    private static ToolCaller oneRequest() {
        ToolCaller toolCaller = mock();
        when(toolCaller.current()).thenReturn(Caller.forNewRequest("local-developer"));
        return toolCaller;
    }

    private static <T> Bounded<T> only(T item) {
        return new Bounded<>(List.of(item), true);
    }

    private static <T> Bounded<T> none() {
        return new Bounded<>(List.of(), false);
    }

    @Test
    void searchParsesTheBirthDate() {
        PatientSearchService search = mock();
        when(search.search(caller.current(), Optional.empty(), Optional.of("Testpatient"),
                Optional.of(PATIENT.dateOfBirth()))).thenReturn(only(PATIENT));
        PatientTool tool = new PatientTool(search, mock(), caller, errors);

        var response = tool.searchPatients(null, "Testpatient", "1968-03-14");

        assertThat(response.patients()).containsExactly(PatientInfo.from(PATIENT));
        assertThat(response.truncated()).isTrue();
    }

    @Test
    void anUnreadableBirthDateSearchesNothing() {
        PatientSearchService search = mock();
        PatientTool tool = new PatientTool(search, mock(), caller, errors);

        assertThatThrownBy(() -> tool.searchPatients(null, "Testpatient", "14 March"))
                .isInstanceOf(ToolFailure.class)
                .hasMessage("dateOfBirth must be a date such as 2026-11-30");
        verifyNoInteractions(search);
    }

    @Test
    void aSummaryWithNothingRecordedHasNoAdmissionAndAllNotices() {
        PatientSummaryService summaries = mock();
        when(summaries.summarise(caller.current(), 1)).thenReturn(new PatientSummary(PATIENT, 58,
                Optional.empty(), none(), none(), none(), none()));
        PatientTool tool = new PatientTool(mock(), summaries, caller, errors);

        PatientSummaryResponse response = tool.getPatientSummary(1L);

        assertThat(response.age()).isEqualTo(58);
        assertThat(response.currentAdmission()).isNull();
        assertThat(response.recentEncounters()).isEmpty();
        assertThat(response.moreEncounters()).isFalse();
        assertThat(response.notices()).containsExactly(DiagnosisHistoryResponse.NOTICE,
                LabResultsResponse.NOTICE,
                MedicationHistoryResponse.NOTICE);
    }

    @Test
    void aRefusedPatientIsAToolError() {
        PatientSummaryService summaries = mock();
        when(summaries.summarise(caller.current(), 1))
                .thenThrow(new PatientNotAccessibleException());
        PatientTool tool = new PatientTool(mock(), summaries, caller, errors);

        assertThatThrownBy(() -> tool.getPatientSummary(1L))
                .isInstanceOf(ToolFailure.class)
                .hasMessage("Patient not found or not accessible");
    }

    @Test
    void admissionDatesBecomeARange() {
        AdmissionService service = mock();
        DateRange range = new DateRange(DAY, null);
        when(service.history(caller.current(), 1, range, new ResultLimit(2))).thenReturn(only(
                new AdmissionRecord(3, AdmissionType.EMERGENCY, AdmissionSource.HOME, "Ward A",
                        TIME, null, null)));
        AdmissionTool tool = new AdmissionTool(service, caller, errors);

        var response = tool.getAdmissionHistory(1L, "2026-11-28", null, 2);

        assertThat(response.fromDate()).isEqualTo(DAY);
        assertThat(response.toDate()).isNull();
        assertThat(response.admissions()).singleElement()
                .extracting(AdmissionEntry::ongoing).isEqualTo(true);
    }

    @Test
    void aDiagnosisHistoryCarriesItsNotice() {
        DiagnosisService service = mock();
        DiagnosisRecord record = new DiagnosisRecord(3, EncounterClass.OUTPATIENT, TIME, "I10",
                "Essential (primary) hypertension", DiagnosisRole.PRIMARY, TIME);
        when(service.history(caller.current(), 1, ResultLimit.of(null))).thenReturn(only(record));

        var response = new DiagnosisTool(service, caller, errors).getDiagnosisHistory(1L, null);

        assertThat(response).isEqualTo(new DiagnosisHistoryResponse(1,
                List.of(DiagnosisEntry.from(record)), true, DiagnosisHistoryResponse.NOTICE));
    }

    @Test
    void aMedicationHistoryCarriesItsNotice() {
        MedicationOrderService service = mock();
        MedicationOrder order = new MedicationOrder(3, "Metformin", "500 mg", "Oral tablet",
                new BigDecimal("500"), "mg", "ORAL", "BID", MedicationStatus.ACTIVE, TIME, DAY,
                null);
        when(service.history(caller.current(), 1, ResultLimit.of(null))).thenReturn(only(order));

        var response = new MedicationOrderTool(service, caller, errors)
                .getMedicationHistory(1L, null);

        assertThat(response).isEqualTo(new MedicationHistoryResponse(1,
                List.of(MedicationOrderEntry.from(order)), true,
                MedicationHistoryResponse.NOTICE));
    }

    @Test
    void theLabTestListIsMapped() {
        LabTestCatalogService catalog = mock();
        when(catalog.list()).thenReturn(only(new LabTest("4548-4", "Hemoglobin A1c")));

        var response = new LabTestTool(catalog, errors).listLabTests();

        assertThat(response.tests())
                .containsExactly(new LabTestInfo("4548-4", "Hemoglobin A1c"));
        assertThat(response.truncated()).isTrue();
    }
}
