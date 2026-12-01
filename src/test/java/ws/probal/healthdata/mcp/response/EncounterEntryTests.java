package ws.probal.healthdata.mcp.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ws.probal.healthdata.domain.encounter.EncounterClass;
import ws.probal.healthdata.domain.encounter.EncounterRecord;

/** The length limit on stored free text. */
class EncounterEntryTests {

    private static EncounterEntry entry(String reason) {
        return EncounterEntry.from(new EncounterRecord(1, EncounterClass.OUTPATIENT,
                Instant.EPOCH, null, reason));
    }

    @ParameterizedTest
    @CsvSource({"499, 499, false", "500, 500, false", "501, 500, true"})
    void cutsAReasonLongerThanTheLimit(int length, int shown, boolean truncated) {
        EncounterEntry entry = entry("a".repeat(length));

        assertThat(entry.reason()).hasSize(shown);
        assertThat(entry.reasonTruncated()).isEqualTo(truncated);
    }

    @Test
    void doesNotSplitACharacterMadeOfTwoUnits() {
        String face = "😀";

        EncounterEntry entry = entry("a".repeat(499) + face + "b");

        assertThat(entry.reason()).isEqualTo("a".repeat(499) + face);
        assertThat(entry.reasonTruncated()).isTrue();
    }

    @Test
    void anAbsentReasonStaysAbsent() {
        assertThat(entry(null).reason()).isNull();
        assertThat(entry(null).reasonTruncated()).isFalse();
    }
}
