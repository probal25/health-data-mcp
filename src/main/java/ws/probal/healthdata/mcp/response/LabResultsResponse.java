package ws.probal.healthdata.mcp.response;

import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import ws.probal.healthdata.application.result.LabHistory;

/**
 * Response of {@code get_lab_results}.
 *
 * @param test      the test that was asked for; left out when results cover every test
 * @param truncated more results exist than are listed
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LabResultsResponse(
        long patientId,
        @Nullable LabTestInfo test,
        List<LabResultEntry> results,
        boolean truncated,
        String notice) {

    public static final String NOTICE = "A result without an abnormalFlag was not assessed; "
            + "do not read it as normal. Pending and cancelled results have no value.";

    public static LabResultsResponse from(long patientId, LabHistory history) {
        return new LabResultsResponse(
                patientId,
                history.test().map(LabTestInfo::from).orElse(null),
                history.results().items().stream().map(LabResultEntry::from).toList(),
                history.results().truncated(),
                NOTICE);
    }
}
