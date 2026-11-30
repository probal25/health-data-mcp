package ws.probal.healthdata.loader.model;

import java.time.Instant;

import ws.probal.healthdata.domain.encounter.AdmissionSource;
import ws.probal.healthdata.domain.encounter.AdmissionType;
import ws.probal.healthdata.domain.encounter.DischargeDisposition;

/** The inpatient stay of an encounter. Discharge fields are {@code null} while ongoing. */
public record SyntheticAdmission(
        AdmissionType type,
        AdmissionSource source,
        String ward,
        Instant admittedAt,
        Instant dischargedAt,
        DischargeDisposition disposition) {
}
