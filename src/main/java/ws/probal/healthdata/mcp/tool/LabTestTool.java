package ws.probal.healthdata.mcp.tool;

import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.service.LabTestCatalogService;
import ws.probal.healthdata.mcp.error.ToolErrorBoundary;
import ws.probal.healthdata.mcp.response.LabTestListResponse;

/** The {@code list_lab_tests} tool. */
@Component
public class LabTestTool {

    private final LabTestCatalogService catalog;
    private final ToolErrorBoundary errors;

    LabTestTool(LabTestCatalogService catalog, ToolErrorBoundary errors) {
        this.catalog = catalog;
        this.errors = errors;
    }

    @McpTool(name = "list_lab_tests",
            title = "List lab tests",
            description = "Lists the kinds of laboratory test known to this server, with the "
                    + "LOINC code to pass to get_lab_results as testType. Returns no patient "
                    + "data.",
            generateOutputSchema = true,
            annotations = @McpTool.McpAnnotations(title = "List lab tests",
                    readOnlyHint = true, destructiveHint = false, idempotentHint = true,
                    openWorldHint = false))
    public LabTestListResponse listLabTests() {
        return errors.call("list_lab_tests",
                () -> LabTestListResponse.from(catalog.list()));
    }
}
