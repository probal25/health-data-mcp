package ws.probal.healthdata.loader.scenario;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** Short notation for the dates, times and numbers written in scenarios. */
final class ScenarioValues {

    private ScenarioValues() {
    }

    /** A UTC time written as {@code 2026-05-11T09:00}. */
    static Instant at(String utcTime) {
        return LocalDateTime.parse(utcTime).toInstant(ZoneOffset.UTC);
    }

    static LocalDate day(String date) {
        return LocalDate.parse(date);
    }

    static BigDecimal number(String value) {
        return new BigDecimal(value);
    }
}
