package ws.probal.healthdata.domain.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class QueryRuleTests {

    @Test
    void dateRangeCoversWholeUtcDays() {
        DateRange range = new DateRange(LocalDate.parse("2026-11-01"),
                LocalDate.parse("2026-11-30"));

        assertThat(range.startInclusive()).contains(Instant.parse("2026-11-01T00:00:00Z"));
        assertThat(range.endExclusive()).contains(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void dateRangeMayBeOpenOrOneDayLong() {
        LocalDate day = LocalDate.parse("2026-11-30");

        assertThat(DateRange.unbounded().startInclusive()).isEmpty();
        assertThat(DateRange.unbounded().endExclusive()).isEmpty();
        assertThat(new DateRange(day, null).endExclusive()).isEmpty();
        assertThat(new DateRange(null, day).startInclusive()).isEmpty();
        assertThat(new DateRange(day, day).endExclusive())
                .contains(Instant.parse("2026-12-01T00:00:00Z"));
    }

    @Test
    void reversedDateRangeIsRejected() {
        assertThatThrownBy(() -> new DateRange(LocalDate.parse("2026-12-01"),
                LocalDate.parse("2026-11-30")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("fromDate must not be after toDate");
    }

    @ParameterizedTest
    @ValueSource(strings = {"1899-12-31", "+10000-01-01", "+999999999-12-31"})
    void unsupportedYearsAreRejected(String text) {
        LocalDate day = LocalDate.parse(text);

        assertThatThrownBy(() -> new DateRange(day, null))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> new DateRange(null, day))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void limitDefaultsToTwenty() {
        assertThat(ResultLimit.of(null).value()).isEqualTo(20);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 20, 100})
    void limitsInsideTheBoundsAreKept(int value) {
        assertThat(ResultLimit.of(value).value()).isEqualTo(value);
    }

    @ParameterizedTest
    @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 101, Integer.MAX_VALUE})
    void limitsOutsideTheBoundsAreRejected(int value) {
        assertThatThrownBy(() -> ResultLimit.of(value))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessage("limit must be between 1 and 100");
    }

    @ParameterizedTest
    @CsvSource({"0, 0, false", "1, 1, false", "2, 2, false", "3, 2, true"})
    void onlyAnExtraRowMarksTheListTruncated(int fetched, int listed, boolean truncated) {
        List<Integer> rows = List.of(1, 2, 3).subList(0, fetched);

        Bounded<Integer> bounded = Bounded.of(rows, new ResultLimit(2));

        assertThat(bounded.items()).containsExactlyElementsOf(rows.subList(0, listed));
        assertThat(bounded.truncated()).isEqualTo(truncated);
    }
}
