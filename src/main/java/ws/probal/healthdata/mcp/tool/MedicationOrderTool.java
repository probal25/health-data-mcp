package ws.probal.healthdata.mcp.tool;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.service.MedicationOrderService;
import ws.probal.healthdata.domain.query.ResultLimit;
import ws.probal.healthdata.mcp.error.ToolErrorBoundary;
import ws.probal.healthdata.mcp.input.ToolCaller;
import ws.probal.healthdata.mcp.response.MedicationHistoryResponse;

/** The {@code get_medication_history} tool. */
@Component
public class MedicationOrderTool {

    private final MedicationOrderService orders;
    private final ToolCaller caller;
    private final ToolErrorBoundary errors;

    MedicationOrderTool(MedicationOrderService orders, ToolCaller caller,
            ToolErrorBoundary errors) {
        this.orders = orders;
        this.caller = caller;
        this.errors = errors;
    }

    @McpTool(name = "get_medication_history",
            title = "Get medication order history",
            description = "Lists one synthetic patient's medication orders, newest first. An "
                    + "order does not show that the medication was given or taken. An order "
                    + "recorded as ACTIVE may be past its end date.",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(title = "Get medication order history",
                    readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    public MedicationHistoryResponse getMedicationHistory(
            @McpToolParam(description = "Internal patient number, from search_patients")
            Long patientId,
            @McpToolParam(required = false,
                    description = "Largest number of orders, 1 to 100. Default 20.")
            @Nullable Integer limit) {
        return errors.call("get_medication_history", () -> MedicationHistoryResponse.from(
                patientId,
                orders.history(caller.current(), patientId, ResultLimit.of(limit))));
    }
}
