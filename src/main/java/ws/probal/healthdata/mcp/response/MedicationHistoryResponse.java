package ws.probal.healthdata.mcp.response;

import java.util.List;

import ws.probal.healthdata.domain.medication.MedicationOrder;
import ws.probal.healthdata.domain.query.Bounded;

/**
 * Response of {@code get_medication_history}.
 *
 * @param truncated more orders exist than are listed
 */
public record MedicationHistoryResponse(
        long patientId,
        List<MedicationOrderEntry> orders,
        boolean truncated,
        String notice) {

    public static final String NOTICE = "These are medication orders. They do not show that any "
            + "medication was given or taken. An ACTIVE order may be past its end date.";

    public static MedicationHistoryResponse from(long patientId,
            Bounded<MedicationOrder> orders) {
        return new MedicationHistoryResponse(patientId,
                orders.items().stream().map(MedicationOrderEntry::from).toList(),
                orders.truncated(), NOTICE);
    }
}
