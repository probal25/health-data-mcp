package ws.probal.healthdata.loader.model;

import java.time.Instant;

import ws.probal.healthdata.domain.diagnosis.DiagnosisRole;

/** A coded condition recorded in an encounter. */
public record SyntheticDiagnosis(String code, DiagnosisRole role, Instant recordedAt) {
}
