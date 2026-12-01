package ws.probal.healthdata.mcp.response;

import java.util.List;

import ws.probal.healthdata.domain.lab.LabTest;
import ws.probal.healthdata.domain.query.Bounded;

/**
 * Response of {@code list_lab_tests}.
 *
 * @param truncated the catalog holds more tests than are listed
 */
public record LabTestListResponse(List<LabTestInfo> tests, boolean truncated) {

    public static LabTestListResponse from(Bounded<LabTest> tests) {
        return new LabTestListResponse(
                tests.items().stream().map(LabTestInfo::from).toList(),
                tests.truncated());
    }
}
