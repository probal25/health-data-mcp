package ws.probal.healthdata.mcp.tool;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.service.DiagnosisService;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.mcp.error.ToolErrorBoundary;
import ws.probal.healthdata.mcp.input.ToolCaller;
import ws.probal.healthdata.mcp.response.DiagnosisHistoryResponse;

/** The {@code get_diagnosis_history} tool. */
@Component
public class DiagnosisTool {

    private final DiagnosisService diagnoses;
    private final ToolCaller caller;
    private final ToolErrorBoundary errors;

    DiagnosisTool(DiagnosisService diagnoses, ToolCaller caller, ToolErrorBoundary errors) {
        this.diagnoses = diagnoses;
        this.caller = caller;
        this.errors = errors;
    }

    @McpTool(name = "get_diagnosis_history",
            title = "Get diagnosis history",
            description = "Lists one synthetic patient's recorded diagnoses, newest first. This "
                    + "is history, not a list of current conditions, and one condition may "
                    + "appear once for each encounter.",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(title = "Get diagnosis history",
                    readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    public DiagnosisHistoryResponse getDiagnosisHistory(
            @McpToolParam(description = "Internal patient number, from search_patients")
            Long patientId,
            @McpToolParam(required = false,
                    description = "Largest number of diagnoses, 1 to 100. Default 20.")
            @Nullable Integer limit) {
        return errors.call("get_diagnosis_history", () -> DiagnosisHistoryResponse.from(patientId,
                diagnoses.history(caller.current(), patientId, ResultLimit.of(limit))));
    }
}
