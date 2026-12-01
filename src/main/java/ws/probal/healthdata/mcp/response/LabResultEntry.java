package ws.probal.healthdata.mcp.response;

import java.math.BigDecimal;
import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import ws.probal.healthdata.domain.lab.AbnormalFlag;
import ws.probal.healthdata.domain.lab.LabResult;
import ws.probal.healthdata.domain.lab.LabResultStatus;

/** One lab result. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record LabResultEntry(
        long encounterId,
        LabTestInfo test,
        LabResultStatus status,
        @Nullable BigDecimal numericValue,
        @Nullable String textValue,
        @Nullable String unit,
        @Nullable ReferenceRange referenceRange,
        @Nullable AbnormalFlag abnormalFlag,
        Instant collectedAt,
        @Nullable Instant resultedAt) {

    /** The range the laboratory reported. It may have only one side. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ReferenceRange(@Nullable BigDecimal low, @Nullable BigDecimal high) {
    }

    public static LabResultEntry from(LabResult result) {
        boolean hasRange = result.referenceLow() != null || result.referenceHigh() != null;
        return new LabResultEntry(
                result.encounterId(),
                LabTestInfo.from(result.test()),
                result.status(),
                result.numericValue(),
                result.textValue(),
                result.unit(),
                hasRange
                        ? new ReferenceRange(result.referenceLow(), result.referenceHigh())
                        : null,
                result.abnormalFlag(),
                result.collectedAt(),
                result.resultedAt());
    }
}
