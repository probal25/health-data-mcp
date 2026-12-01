package ws.probal.healthdata.loader.writer;

import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;

/** What the database about to be loaded already holds. */
public final class TargetDatabase {

    /** Every table the loader writes, parents before children. */
    public static final List<String> TABLES = List.of("diagnosis_code", "lab_test", "drug",
            "patient", "patient_assignment", "encounter", "admission", "diagnosis",
            "lab_result", "medication");

    private final JdbcTemplate jdbc;

    public TargetDatabase(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<String> tablesWithRows() {
        return TABLES.stream()
                // The table names are the constants above, never input.
                .filter(table -> jdbc.queryForObject(
                        "SELECT EXISTS (SELECT 1 FROM " + table + ")", Boolean.class))
                .toList();
    }
}
