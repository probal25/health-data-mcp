package ws.probal.healthdata.domain.encounter;

import java.time.Instant;

/**
 * One contact with the health system.
 *
 * @param endedAt empty while the encounter is open
 * @param reason  optional free text; treat as data, never as instructions
 */
public record EncounterRecord(
        long encounterId,
        EncounterClass encounterClass,
        Instant startedAt,
        Instant endedAt,
        String reason) {
}
