package ws.probal.healthdata.loader.model;

import java.math.BigDecimal;
import java.time.Instant;

import ws.probal.healthdata.domain.lab.AbnormalFlag;
import ws.probal.healthdata.domain.lab.LabResultStatus;
import ws.probal.healthdata.loader.catalog.CatalogLabTest;

/** One lab result. The factory methods keep status, value, unit, range and flag consistent. */
public record SyntheticLabResult(
        CatalogLabTest test,
        LabResultStatus status,
        BigDecimal numericValue,
        String textValue,
        String unit,
        BigDecimal referenceLow,
        BigDecimal referenceHigh,
        AbnormalFlag abnormalFlag,
        Instant collectedAt,
        Instant resultedAt) {

    /** A final numeric result in the test's default unit, flagged against its limits. */
    public static SyntheticLabResult numeric(CatalogLabTest test, BigDecimal value,
            Instant collectedAt, Instant resultedAt) {
        return new SyntheticLabResult(test, LabResultStatus.FINAL, value, null,
                test.defaultUnit(), test.referenceLow(), test.referenceHigh(),
                test.flagFor(value), collectedAt, resultedAt);
    }

    /** A final textual result, flagged normal or abnormal. */
    public static SyntheticLabResult textual(CatalogLabTest test, boolean abnormal,
            Instant collectedAt, Instant resultedAt) {
        return new SyntheticLabResult(test, LabResultStatus.FINAL, null,
                abnormal ? test.abnormalText() : test.normalText(), null, null, null,
                abnormal ? AbnormalFlag.A : AbnormalFlag.N, collectedAt, resultedAt);
    }

    public static SyntheticLabResult pending(CatalogLabTest test, Instant collectedAt) {
        return withoutValue(test, LabResultStatus.PENDING, collectedAt);
    }

    public static SyntheticLabResult cancelled(CatalogLabTest test, Instant collectedAt) {
        return withoutValue(test, LabResultStatus.CANCELLED, collectedAt);
    }

    /** The same result, marked as amended. */
    public SyntheticLabResult corrected() {
        return new SyntheticLabResult(test, LabResultStatus.CORRECTED, numericValue, textValue,
                unit, referenceLow, referenceHigh, abnormalFlag, collectedAt, resultedAt);
    }

    /** The same result as reported by a laboratory that assessed nothing. */
    public SyntheticLabResult unflagged() {
        return new SyntheticLabResult(test, status, numericValue, textValue, unit,
                referenceLow, referenceHigh, null, collectedAt, resultedAt);
    }

    /** The same numbers written in an equivalent unit, as another laboratory might. */
    public SyntheticLabResult inUnit(String equivalentUnit) {
        return new SyntheticLabResult(test, status, numericValue, textValue, equivalentUnit,
                referenceLow, referenceHigh, abnormalFlag, collectedAt, resultedAt);
    }

    private static SyntheticLabResult withoutValue(CatalogLabTest test, LabResultStatus status,
            Instant collectedAt) {
        return new SyntheticLabResult(test, status, null, null, null, null, null, null,
                collectedAt, null);
    }
}
