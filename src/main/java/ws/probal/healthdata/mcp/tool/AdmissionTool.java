package ws.probal.healthdata.mcp.tool;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.service.AdmissionService;
import ws.probal.healthdata.domain.query.DateRange;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.mcp.error.ToolErrorBoundary;
import ws.probal.healthdata.mcp.input.DateInputs;
import ws.probal.healthdata.mcp.input.ToolCaller;
import ws.probal.healthdata.mcp.response.AdmissionHistoryResponse;

/** The {@code get_admission_history} tool. */
@Component
public class AdmissionTool {

    private final AdmissionService admissions;
    private final ToolCaller caller;
    private final ToolErrorBoundary errors;

    AdmissionTool(AdmissionService admissions, ToolCaller caller, ToolErrorBoundary errors) {
        this.admissions = admissions;
        this.caller = caller;
        this.errors = errors;
    }

    @McpTool(name = "get_admission_history",
            title = "Get admission history",
            description = "Lists one synthetic patient's inpatient stays, newest first, "
                    + "including an ongoing one. With dates, lists the stays that overlap "
                    + "those whole UTC days, both ends included. Outpatient and emergency "
                    + "visits without admission are not listed.",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(title = "Get admission history",
                    readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    public AdmissionHistoryResponse getAdmissionHistory(
            @McpToolParam(description = "Internal patient number, from search_patients")
            Long patientId,
            @McpToolParam(required = false,
                    description = "First day of interest, such as 2026-01-31")
            @Nullable String fromDate,
            @McpToolParam(required = false,
                    description = "Last day of interest, such as 2026-12-31")
            @Nullable String toDate,
            @McpToolParam(required = false,
                    description = "Largest number of admissions, 1 to 100. Default 20.")
            @Nullable Integer limit) {
        return errors.call("get_admission_history", () -> {
            DateRange range = new DateRange(DateInputs.parse("fromDate", fromDate),
                    DateInputs.parse("toDate", toDate));
            return AdmissionHistoryResponse.from(patientId, range, admissions.history(
                    caller.current(), patientId, range, ResultLimit.of(limit)));
        });
    }
}
