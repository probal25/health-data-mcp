package ws.probal.healthdata.support;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import ws.probal.healthdata.loader.model.SyntheticDataset;
import ws.probal.healthdata.loader.run.DatasetAssembler;
import ws.probal.healthdata.loader.run.DatasetSize;
import ws.probal.healthdata.loader.run.LoaderProperties;
import ws.probal.healthdata.loader.run.SyntheticDataLoader;

/** Builds and loads the synthetic dataset in tests, with a controlled "today". */
public final class SyntheticData {

    public static final LocalDate AS_OF_DATE = LocalDate.of(2026, 11, 30);
    public static final long SEED = 20261130L;

    private SyntheticData() {
    }

    public static LoaderProperties settings(DatasetSize size) {
        return new LoaderProperties(size, AS_OF_DATE, SEED);
    }

    /** Assembles as if today were the "as of" date of the settings. */
    public static SyntheticDataset assemble(LoaderProperties settings) {
        Instant today = settings.asOfDate().atStartOfDay(ZoneOffset.UTC).toInstant();
        return new DatasetAssembler(Clock.fixed(today, ZoneOffset.UTC)).assemble(settings);
    }

    /** Loads through the connection, which should belong to the loader role. */
    public static Map<String, Integer> load(Connection connection, SyntheticDataset dataset) {
        return new SyntheticDataLoader(new SingleConnectionDataSource(connection, true))
                .load(dataset);
    }

    public static Map<String, Integer> load(Connection connection, DatasetSize size) {
        return load(connection, assemble(settings(size)));
    }
}
