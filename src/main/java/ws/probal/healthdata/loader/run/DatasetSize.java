package ws.probal.healthdata.loader.run;

/** How many patients to load, scenario patients included. */
public enum DatasetSize {
    SMALL(50), LARGE(2000);

    private final int patients;

    DatasetSize(int patients) {
        this.patients = patients;
    }

    public int patients() {
        return patients;
    }
}
