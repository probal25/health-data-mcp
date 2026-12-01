package ws.probal.healthdata.mcp.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import ws.probal.healthdata.application.access.Caller;
import ws.probal.healthdata.application.result.LabHistory;
import ws.probal.healthdata.application.service.LabResultService;
import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.lab.LabResultStatus;
import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.mcp.error.ToolErrorBoundary;
import ws.probal.healthdata.mcp.error.ToolFailure;
import ws.probal.healthdata.mcp.input.ToolCaller;
import ws.probal.healthdata.mcp.response.LabResultEntry;
import ws.probal.healthdata.mcp.response.LabResultsResponse;
import ws.probal.healthdata.mcp.response.LabTestInfo;

class LabResultToolTests {

    private static final LabTest POTASSIUM = new LabTest("2823-3", "Potassium");
    private static final Instant COLLECTED = Instant.parse("2026-11-28T14:40:00Z");

    private final LabResultService service = mock(LabResultService.class);
    private final ToolCaller caller = oneRequest();
    private final LabResultTool tool =
            new LabResultTool(service, caller, new ToolErrorBoundary());

    /** A real caller is new for every call, so substitutes get one fixed request. */
    private static ToolCaller oneRequest() {
        ToolCaller toolCaller = mock();
        when(toolCaller.current()).thenReturn(Caller.forNewRequest("local-developer"));
        return toolCaller;
    }

    private static LabResult pending() {
        return new LabResult(3, POTASSIUM, LabResultStatus.PENDING, null, null, null, null, null,
                null, COLLECTED, null);
    }

    private void returns(Optional<LabTest> test, Optional<String> code, ResultLimit limit,
            LabResult result) {
        when(service.history(caller.current(), 1, code, limit)).thenReturn(
                new LabHistory(test, new Bounded<>(List.of(result), true)));
    }

    @Test
    void usesTheDefaultsAndLeavesEmptyValuesOut() {
        returns(Optional.empty(), Optional.empty(), ResultLimit.of(null), pending());

        LabResultsResponse response = tool.getLabResults(1L, null, null);

        assertThat(response).isEqualTo(new LabResultsResponse(1, null,
                List.of(new LabResultEntry(3, new LabTestInfo("2823-3", "Potassium"),
                        LabResultStatus.PENDING, null, null, null, null, null, COLLECTED, null)),
                true, LabResultsResponse.NOTICE));
    }

    @Test
    void passesTheTestAndLimitOnAndKeepsAOneSidedRange() {
        LabResult oneSided = new LabResult(3, POTASSIUM, LabResultStatus.FINAL, BigDecimal.ONE,
                null, "mmol/L", new BigDecimal("3.5"), null, null, COLLECTED, COLLECTED);
        returns(Optional.of(POTASSIUM), Optional.of("2823-3"), new ResultLimit(5), oneSided);

        LabResultsResponse response = tool.getLabResults(1L, "2823-3", 5);

        assertThat(response.test()).isEqualTo(new LabTestInfo("2823-3", "Potassium"));
        assertThat(response.results()).singleElement()
                .extracting(LabResultEntry::referenceRange)
                .isEqualTo(new LabResultEntry.ReferenceRange(new BigDecimal("3.5"), null));
    }

    @Test
    void anOversizedLimitIsAToolErrorAndReadsNothing() {
        assertThatThrownBy(() -> tool.getLabResults(1L, null, 101))
                .isInstanceOf(ToolFailure.class)
                .hasMessage("limit must be between 1 and 100");

        verifyNoInteractions(service);
    }
}
