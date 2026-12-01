package ws.probal.healthdata.mcp.response;

import java.time.LocalDate;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.query.Bounded;
import ws.probal.healthdata.domain.query.DateRange;

/**
 * Response of {@code get_admission_history}.
 *
 * @param fromDate  the first day asked for, so a caller can see which filter applied
 * @param toDate    the last day asked for
 * @param truncated more admissions exist than are listed
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdmissionHistoryResponse(
        long patientId,
        @Nullable LocalDate fromDate,
        @Nullable LocalDate toDate,
        List<AdmissionEntry> admissions,
        boolean truncated) {

    public static AdmissionHistoryResponse from(long patientId, DateRange range,
            Bounded<AdmissionRecord> admissions) {
        return new AdmissionHistoryResponse(patientId, range.from(), range.to(),
                admissions.items().stream().map(AdmissionEntry::from).toList(),
                admissions.truncated());
    }
}
