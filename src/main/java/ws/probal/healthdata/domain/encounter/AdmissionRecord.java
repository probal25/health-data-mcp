package ws.probal.healthdata.domain.encounter;

import java.time.Instant;

/**
 * An inpatient stay.
 *
 * @param dischargedAt empty while the stay is ongoing
 * @param disposition  set exactly when {@code dischargedAt} is set
 */
public record AdmissionRecord(
        long encounterId,
        AdmissionType type,
        AdmissionSource source,
        String ward,
        Instant admittedAt,
        Instant dischargedAt,
        DischargeDisposition disposition) {

    public boolean ongoing() {
        return dischargedAt == null;
    }
}
