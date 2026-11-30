package ws.probal.healthdata.loader;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import ws.probal.healthdata.loader.run.DatasetSize;
import ws.probal.healthdata.support.DatabaseTest;
import ws.probal.healthdata.support.SyntheticData;
import ws.probal.healthdata.support.TestPostgres;

/** The loaded data obeys the rules the database does not enforce, and each check works. */
class SyntheticDataRuleTests extends DatabaseTest {

    @ParameterizedTest
    @EnumSource(DatasetSize.class)
    void loadedDataObeysEveryRule(DatasetSize size) throws SQLException {
        SyntheticData.load(loader, size);
        // Without fresh statistics the checks take minutes on the large dataset.
        try (Connection owner = connect(TestPostgres.OWNER)) {
            execute(owner, "ANALYZE " + TABLES);
        }

        for (DataRule rule : DataRule.values()) {
            assertThat(violations(rule)).as("%s", rule).isZero();
        }
    }

    static Stream<DataRule> rules() {
        return Stream.of(DataRule.values());
    }

    @ParameterizedTest
    @MethodSource("rules")
    void aPlantedBadRowFailsItsRule(DataRule rule) throws SQLException {
        SyntheticData.load(loader, DatasetSize.SMALL);

        execute(loader, rule.plantedViolation());

        assertThat(violations(rule)).isPositive();
    }

    private long violations(DataRule rule) throws SQLException {
        return queryLong(loader, "SELECT count(*) FROM (" + rule.offendingRows() + ") offending");
    }
}
