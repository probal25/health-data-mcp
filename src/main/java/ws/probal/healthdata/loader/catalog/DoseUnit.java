package ws.probal.healthdata.loader.catalog;

/** The dose units an order may use. */
public enum DoseUnit {
    MG("mg"), G("g"), MCG("mcg"), MEQ("mEq"), UNITS("units");

    private final String text;

    DoseUnit(String text) {
        this.text = text;
    }

    /** The value stored in {@code medication.dose_unit}. */
    public String text() {
        return text;
    }
}
