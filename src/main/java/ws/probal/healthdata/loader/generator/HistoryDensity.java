package ws.probal.healthdata.loader.generator;

/** How busy a generated history is. */
public enum HistoryDensity {

    /** A realistic few contacts. */
    TYPICAL(1, 6, 25),
    /** Many contacts, to give the database enough rows for query plans. */
    DENSE(10, 14, 45);

    private final int minEncounters;
    private final int maxEncounters;
    private final int inpatientPercent;

    HistoryDensity(int minEncounters, int maxEncounters, int inpatientPercent) {
        this.minEncounters = minEncounters;
        this.maxEncounters = maxEncounters;
        this.inpatientPercent = inpatientPercent;
    }

    int minEncounters() {
        return minEncounters;
    }

    int maxEncounters() {
        return maxEncounters;
    }

    int inpatientPercent() {
        return inpatientPercent;
    }
}
