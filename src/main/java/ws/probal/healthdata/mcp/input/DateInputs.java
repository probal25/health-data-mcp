package ws.probal.healthdata.mcp.input;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import ws.probal.healthdata.domain.query.InvalidRequestException;

/** Reads the dates a client sends as text. */
public final class DateInputs {

    /** Four-digit years only: Java alone would also accept signed, longer ones. */
    private static final Pattern ISO_DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    private DateInputs() {
    }

    /**
     * @param name  the argument name, used in the message; the rejected text is not repeated
     * @param value text such as {@code 2026-11-30}, or {@code null} when the argument is absent
     * @return the date, or {@code null} when the argument is absent
     */
    public static @Nullable LocalDate parse(String name, @Nullable String value) {
        if (value == null) {
            return null;
        }
        if (ISO_DATE.matcher(value).matches()) {
            try {
                return LocalDate.parse(value);
            } catch (DateTimeException impossibleDate) {
                // Reported below, like any other unreadable date.
            }
        }
        throw new InvalidRequestException(name + " must be a date such as 2026-11-30");
    }
}
