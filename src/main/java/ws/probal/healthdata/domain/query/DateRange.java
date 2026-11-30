package ws.probal.healthdata.domain.query;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

/**
 * Whole UTC days, both ends included. Either end may be absent.
 *
 * @param from first day, or {@code null} for no lower bound
 * @param to   last day, or {@code null} for no upper bound
 */
public record DateRange(LocalDate from, LocalDate to) {

    private static final int MIN_YEAR = 1900;
    private static final int MAX_YEAR = 9999;

    public DateRange {
        requireSupported("fromDate", from);
        requireSupported("toDate", to);
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidRequestException("fromDate must not be after toDate");
        }
    }

    public static DateRange unbounded() {
        return new DateRange(null, null);
    }

    /** The first instant inside the range. */
    public Optional<Instant> startInclusive() {
        return Optional.ofNullable(from).map(DateRange::startOfDay);
    }

    /** The first instant after the range. */
    public Optional<Instant> endExclusive() {
        return Optional.ofNullable(to).map(day -> startOfDay(day.plusDays(1)));
    }

    private static Instant startOfDay(LocalDate day) {
        return day.atStartOfDay(ZoneOffset.UTC).toInstant();
    }

    private static void requireSupported(String name, LocalDate day) {
        if (day != null && (day.getYear() < MIN_YEAR || day.getYear() > MAX_YEAR)) {
            throw new InvalidRequestException(
                    name + " must be between years " + MIN_YEAR + " and " + MAX_YEAR);
        }
    }
}
