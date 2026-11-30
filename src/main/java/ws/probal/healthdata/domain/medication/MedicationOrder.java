package ws.probal.healthdata.domain.medication;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * An order or prescription. It does not show that the medication was given or taken.
 *
 * @param status  as recorded; an {@code ACTIVE} order may be past its end date
 * @param endDate optional for an active order
 */
public record MedicationOrder(
        long encounterId,
        String genericName,
        String strength,
        String dosageForm,
        BigDecimal doseAmount,
        String doseUnit,
        String route,
        String frequency,
        MedicationStatus status,
        Instant orderedAt,
        LocalDate startDate,
        LocalDate endDate) {
}
