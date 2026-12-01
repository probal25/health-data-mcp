package ws.probal.healthdata.mcp.tool;

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.service.LabResultService;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.mcp.error.ToolErrorBoundary;
import ws.probal.healthdata.mcp.input.ToolCaller;
import ws.probal.healthdata.mcp.response.LabResultsResponse;

/** The {@code get_lab_results} tool. */
@Component
public class LabResultTool {

    private final LabResultService labResults;
    private final ToolCaller caller;
    private final ToolErrorBoundary errors;

    LabResultTool(LabResultService labResults, ToolCaller caller, ToolErrorBoundary errors) {
        this.labResults = labResults;
        this.caller = caller;
        this.errors = errors;
    }

    @McpTool(name = "get_lab_results",
            title = "Get lab results",
            description = "Lists one synthetic patient's laboratory results, newest first by "
                    + "collection time, for every test or for one test. Includes pending and "
                    + "cancelled results, which have no value. A result without an abnormal flag "
                    + "was not assessed; it is not known to be normal.",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(title = "Get lab results",
                    readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    public LabResultsResponse getLabResults(
            @McpToolParam(description = "Internal patient number, from search_patients")
            Long patientId,
            @McpToolParam(required = false,
                    description = "LOINC code of one test, such as 4548-4, as listed by "
                            + "list_lab_tests. Leave out for every test.")
            @Nullable String testType,
            @McpToolParam(required = false,
                    description = "Largest number of results, 1 to 100. Default 20.")
            @Nullable Integer limit) {
        return errors.call("get_lab_results", () -> LabResultsResponse.from(patientId,
                labResults.history(caller.current(), patientId, Optional.ofNullable(testType),
                        ResultLimit.of(limit))));
    }
}
