package ws.probal.healthdata.loader.generator;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

import ws.probal.healthdata.loader.catalog.CatalogLabTest;
import ws.probal.healthdata.loader.model.SyntheticLabResult;

/**
 * A reported result: mostly normal, sometimes abnormal, occasionally corrected or cancelled.
 */
final class LabResultGenerator {

    private static final int ABNORMAL_PERCENT = 30;
    private static final int CORRECTED_PERCENT = 3;
    private static final int CANCELLED_PERCENT = 3;

    private LabResultGenerator() {
    }

    static SyntheticLabResult reported(SeededChoices choices, CatalogLabTest test,
            Instant collectedAt) {
        if (choices.chance(CANCELLED_PERCENT)) {
            return SyntheticLabResult.cancelled(test, collectedAt);
        }
        Instant resultedAt = collectedAt.plus(Duration.ofMinutes(choices.between(30, 360)));
        boolean abnormal = choices.chance(ABNORMAL_PERCENT);
        SyntheticLabResult result = test.textual()
                ? SyntheticLabResult.textual(test, abnormal, collectedAt, resultedAt)
                : SyntheticLabResult.numeric(test, value(choices, test, abnormal), collectedAt,
                        resultedAt);
        return choices.chance(CORRECTED_PERCENT) ? result.corrected() : result;
    }

    /** A value inside or outside the reference range, at the precision of that range. */
    private static BigDecimal value(SeededChoices choices, CatalogLabTest test,
            boolean abnormal) {
        BigDecimal low = test.referenceLow();
        BigDecimal high = test.referenceHigh();
        int decimals = Math.max(low == null ? 0 : low.scale(), high == null ? 0 : high.scale());
        double value;
        if (!abnormal) {
            // A missing bound is replaced by a plausible one for the normal values.
            double from = low != null ? low.doubleValue() : high.doubleValue() * 0.4;
            double to = high != null ? high.doubleValue() : low.doubleValue() * 1.8;
            value = choices.between(from, to);
        } else if (high == null || (low != null && choices.chance(50))) {
            value = low.doubleValue() * choices.between(0.7, 0.97);
        } else {
            value = high.doubleValue() * choices.between(1.03, 1.5);
        }
        return BigDecimal.valueOf(value).setScale(decimals, RoundingMode.HALF_UP);
    }
}
