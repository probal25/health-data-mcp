package ws.probal.healthdata.mcp.response;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

import com.fasterxml.jackson.annotation.JsonInclude;

import ws.probal.healthdata.domain.encounter.EncounterClass;
import ws.probal.healthdata.domain.encounter.EncounterRecord;

/**
 * One contact with the health system.
 *
 * @param reason          stored free text, cut at {@value #MAX_REASON_LENGTH} characters
 * @param reasonTruncated the stored reason is longer than the one shown
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record EncounterEntry(
        long encounterId,
        EncounterClass encounterClass,
        Instant startedAt,
        @Nullable Instant endedAt,
        @Nullable String reason,
        boolean reasonTruncated) {

    /** Limits how much stored text, which could be instruction-like, reaches a model. */
    public static final int MAX_REASON_LENGTH = 500;

    public static EncounterEntry from(EncounterRecord encounter) {
        String reason = encounter.reason();
        // Counted in code points, so a character is never cut in half.
        boolean truncated = reason != null
                && reason.codePointCount(0, reason.length()) > MAX_REASON_LENGTH;
        if (truncated) {
            reason = reason.substring(0, reason.offsetByCodePoints(0, MAX_REASON_LENGTH));
        }
        return new EncounterEntry(encounter.encounterId(), encounter.encounterClass(),
                encounter.startedAt(), encounter.endedAt(), reason, truncated);
    }
}
