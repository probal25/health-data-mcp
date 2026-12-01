package ws.probal.healthdata.mcp.input;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import ws.probal.healthdata.domain.query.InvalidRequestException;

class DateInputsTests {

    @Test
    void readsAnIsoDateAndKeepsAbsenceAbsent() {
        assertThat(DateInputs.parse("fromDate", "2024-02-29"))
                .isEqualTo(LocalDate.of(2024, 2, 29));
        assertThat(DateInputs.parse("fromDate", null)).isNull();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "2026-2-1", "01-02-2026", "2026-02-29", "2026-13-01",
            "2026-02-01T00:00:00Z", " 2026-02-01", "+12026-02-01", "-2026-02-01", "yesterday"})
    void rejectsAnythingElseWithoutRepeatingIt(String value) {
        assertThatThrownBy(() -> DateInputs.parse("fromDate", value))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("fromDate must be a date such as 2026-11-30");
    }
}
