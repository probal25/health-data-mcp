package ws.probal.healthdata.loader.catalog;

import java.math.BigDecimal;

import ws.probal.healthdata.domain.lab.AbnormalFlag;

/**
 * A lab test and how the dataset reports it. A test is either numeric, with optional
 * reference and critical limits, or textual. All limits are illustrative, not clinical.
 *
 * @param name         a short name chosen for this project, not the official LOINC name
 * @param defaultUnit  optional; a UCUM unit
 * @param normalText   set for a textual test only
 * @param abnormalText set for a textual test only
 */
public record CatalogLabTest(
        String loincCode,
        String name,
        String defaultUnit,
        BigDecimal referenceLow,
        BigDecimal referenceHigh,
        BigDecimal criticalLow,
        BigDecimal criticalHigh,
        String normalText,
        String abnormalText) {

    public boolean textual() {
        return normalText != null;
    }

    /** The flag a laboratory would report, or {@code null} when there is no range to judge by. */
    public AbnormalFlag flagFor(BigDecimal value) {
        if (referenceLow == null && referenceHigh == null) {
            return null;
        }
        if (below(value, criticalLow)) {
            return AbnormalFlag.LL;
        }
        if (above(value, criticalHigh)) {
            return AbnormalFlag.HH;
        }
        if (below(value, referenceLow)) {
            return AbnormalFlag.L;
        }
        return above(value, referenceHigh) ? AbnormalFlag.H : AbnormalFlag.N;
    }

    private static boolean below(BigDecimal value, BigDecimal limit) {
        return limit != null && value.compareTo(limit) < 0;
    }

    private static boolean above(BigDecimal value, BigDecimal limit) {
        return limit != null && value.compareTo(limit) > 0;
    }
}
