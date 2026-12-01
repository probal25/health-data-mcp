package ws.probal.healthdata.mcp.response;

import java.time.Instant;

import ws.probal.healthdata.domain.diagnosis.DiagnosisRecord;
import ws.probal.healthdata.domain.diagnosis.DiagnosisRole;
import ws.probal.healthdata.domain.encounter.EncounterClass;

/** A condition recorded in one encounter. */
public record DiagnosisEntry(
        long encounterId,
        EncounterClass encounterClass,
        Instant encounterStartedAt,
        String diagnosisCode,
        String description,
        DiagnosisRole role,
        Instant recordedAt) {

    public static DiagnosisEntry from(DiagnosisRecord diagnosis) {
        return new DiagnosisEntry(diagnosis.encounterId(), diagnosis.encounterClass(),
                diagnosis.encounterStartedAt(), diagnosis.diagnosisCode(),
                diagnosis.description(), diagnosis.role(), diagnosis.recordedAt());
    }
}
