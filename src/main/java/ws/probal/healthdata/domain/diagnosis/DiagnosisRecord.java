package ws.probal.healthdata.domain.diagnosis;

import java.time.Instant;

import ws.probal.healthdata.domain.encounter.EncounterClass;

/** A condition recorded in one encounter. It is history, not proof the condition is current. */
public record DiagnosisRecord(
        long encounterId,
        EncounterClass encounterClass,
        Instant encounterStartedAt,
        String diagnosisCode,
        String description,
        DiagnosisRole role,
        Instant recordedAt) {
}
