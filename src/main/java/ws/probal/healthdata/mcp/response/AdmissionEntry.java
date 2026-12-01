package ws.probal.healthdata.mcp.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import ws.probal.healthdata.domain.encounter.AdmissionRecord;
import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;

/** One inpatient stay. An ongoing stay has no discharge time or disposition. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record AdmissionEntry(
        long encounterId,
        AdmissionType type,
        AdmissionSource source,
        String ward,
        Instant admittedAt,
        @Nullable Instant dischargedAt,
        @Nullable DischargeDisposition disposition,
        boolean ongoing) {

    public static AdmissionEntry from(AdmissionRecord admission) {
        return new AdmissionEntry(admission.encounterId(), admission.type(), admission.source(),
                admission.ward(), admission.admittedAt(), admission.dischargedAt(),
                admission.disposition(), admission.ongoing());
    }
}
