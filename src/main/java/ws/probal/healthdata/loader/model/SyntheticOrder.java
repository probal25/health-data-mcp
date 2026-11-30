package ws.probal.healthdata.loader.model;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;

import ws.probal.healthdata.domain.medication.MedicationStatus;
import ws.probal.healthdata.loader.catalog.CatalogDrug;

/**
 * A medication order. It starts on the day, in UTC, it was ordered.
 *
 * @param endDate {@code null} for an open-ended active order
 */
public record SyntheticOrder(
        CatalogDrug drug,
        MedicationStatus status,
        Instant orderedAt,
        LocalDate startDate,
        LocalDate endDate) {

    public static SyntheticOrder active(CatalogDrug drug, Instant orderedAt) {
        return order(drug, MedicationStatus.ACTIVE, orderedAt, null);
    }

    public static SyntheticOrder activeUntil(CatalogDrug drug, Instant orderedAt,
            LocalDate plannedEnd) {
        return order(drug, MedicationStatus.ACTIVE, orderedAt, plannedEnd);
    }

    public static SyntheticOrder completed(CatalogDrug drug, Instant orderedAt,
            LocalDate endDate) {
        return order(drug, MedicationStatus.COMPLETED, orderedAt, endDate);
    }

    public static SyntheticOrder stopped(CatalogDrug drug, Instant orderedAt, LocalDate endDate) {
        return order(drug, MedicationStatus.STOPPED, orderedAt, endDate);
    }

    private static SyntheticOrder order(CatalogDrug drug, MedicationStatus status,
            Instant orderedAt, LocalDate endDate) {
        return new SyntheticOrder(drug, status, orderedAt,
                LocalDate.ofInstant(orderedAt, ZoneOffset.UTC), endDate);
    }
}
