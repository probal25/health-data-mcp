package ws.probal.healthdata.loader.catalog;

import java.math.BigDecimal;

/**
 * A drug product and the one dose the dataset orders it with. No RxNorm code is stored.
 * The doses are illustrative, not prescribing advice.
 */
public record CatalogDrug(
        String genericName,
        String strength,
        String dosageForm,
        BigDecimal doseAmount,
        DoseUnit doseUnit,
        Route route,
        Frequency frequency) {
}
