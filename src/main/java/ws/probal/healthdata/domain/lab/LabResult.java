package ws.probal.healthdata.domain.lab;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One lab result. Pending and cancelled results have no value. A final or corrected
 * result has either a numeric value with a unit, or a textual value.
 *
 * @param referenceLow  optional; a range may be one-sided
 * @param referenceHigh optional; a range may be one-sided
 * @param abnormalFlag  empty means "not assessed", never "normal"
 * @param resultedAt    empty until the result is reported
 */
public record LabResult(
        long encounterId,
        LabTest test,
        LabResultStatus status,
        BigDecimal numericValue,
        String textValue,
        String unit,
        BigDecimal referenceLow,
        BigDecimal referenceHigh,
        AbnormalFlag abnormalFlag,
        Instant collectedAt,
        Instant resultedAt) {
}
