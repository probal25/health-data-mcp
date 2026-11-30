package ws.probal.healthdata.loader.catalog;

import java.util.List;

/** Names for synthetic people. Every family name is obviously invented. */
public final class FakeNames {

    public static final List<String> GIVEN = List.of(
            "Asha", "Ravi", "Nora", "Omar", "Lena", "Mateo", "Priya", "Jonas", "Mei", "Tariq",
            "Sofia", "Kwame", "Sam", "Elif", "Daniel", "Yuki", "Amara", "Lucas", "Hana", "Ivan",
            "Zara", "Ana", "Noor", "Felix");

    public static final List<String> FAMILY = List.of(
            "Testpatient", "Sampleson", "Mockwell", "Fakeman", "Exampleton", "Placeholder",
            "Synthetica", "Demoworth", "Dummyfield", "Pretendson", "Specimen", "Fictional",
            "Notreal", "Invented", "Madeup");

    private FakeNames() {
    }
}
