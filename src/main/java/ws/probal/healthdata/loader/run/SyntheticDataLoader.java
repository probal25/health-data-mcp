package ws.probal.healthdata.loader.run;

import java.util.List;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

import ws.probal.healthdata.loader.model.SyntheticDataset;
import ws.probal.healthdata.loader.writer.SyntheticDataWriter;
import ws.probal.healthdata.loader.writer.TargetDatabase;

/**
 * Loads a dataset into an empty database, completely or not at all. The transaction is
 * {@code READ COMMITTED}, which the admission triggers require.
 */
public final class SyntheticDataLoader {

    private final TargetDatabase database;
    private final SyntheticDataWriter writer;
    private final TransactionTemplate transaction;

    public SyntheticDataLoader(DataSource dataSource) {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        database = new TargetDatabase(jdbc);
        writer = new SyntheticDataWriter(jdbc);
        transaction = new TransactionTemplate(new JdbcTransactionManager(dataSource));
        transaction.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
    }

    /**
     * Returns the number of rows written to each table.
     *
     * @throws DatabaseNotEmptyException when any table already has rows
     */
    public Map<String, Integer> load(SyntheticDataset dataset) {
        return transaction.execute(status -> {
            List<String> filled = database.tablesWithRows();
            if (!filled.isEmpty()) {
                throw new DatabaseNotEmptyException(filled);
            }
            return writer.write(dataset);
        });
    }
}
