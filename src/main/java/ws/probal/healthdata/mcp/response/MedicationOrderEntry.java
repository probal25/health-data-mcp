package ws.probal.healthdata.mcp.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.medication.MedicationStatus;

/** One medication order. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MedicationOrderEntry(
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
        @Nullable LocalDate endDate) {

    public static MedicationOrderEntry from(MedicationOrder order) {
        return new MedicationOrderEntry(order.encounterId(), order.genericName(),
                order.strength(), order.dosageForm(), order.doseAmount(), order.doseUnit(),
                order.route(), order.frequency(), order.status(), order.orderedAt(),
                order.startDate(), order.endDate());
    }
}
