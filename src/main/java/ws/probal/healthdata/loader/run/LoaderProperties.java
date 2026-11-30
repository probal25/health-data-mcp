package ws.probal.healthdata.loader.run;

import java.time.LocalDate;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * Settings of a load.
 *
 * @param size     how many patients
 * @param asOfDate the day the data describes; nothing happens after noon UTC on it
 * @param seed     fixes the generated patients
 */
@ConfigurationProperties("healthdata.synthetic")
public record LoaderProperties(
        @DefaultValue("small") DatasetSize size,
        @DefaultValue("2026-11-30") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate asOfDate,
        @DefaultValue("20261130") long seed) {
}
