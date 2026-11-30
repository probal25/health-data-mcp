package ws.probal.healthdata.persistence.repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/** Reads and binds column types the same way in every repository. */
final class Columns {

    private Columns() {
    }

    /** A {@code timestamptz} column, or {@code null} when empty. */
    static Instant instant(ResultSet row, String column) throws SQLException {
        OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    /** A {@code date} column, or {@code null} when empty. */
    static LocalDate date(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDate.class);
    }

    /** A {@code text} column holding an allowed value, or {@code null} when empty. */
    static <E extends Enum<E>> E value(ResultSet row, String column, Class<E> type)
            throws SQLException {
        String value = row.getString(column);
        return value == null ? null : Enum.valueOf(type, value);
    }

    /** The PostgreSQL driver binds {@code OffsetDateTime} but not {@code Instant}. */
    static OffsetDateTime parameter(Instant instant) {
        return instant.atOffset(ZoneOffset.UTC);
    }
}
