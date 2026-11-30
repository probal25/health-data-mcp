package ws.probal.healthdata.loader.generator;

import java.util.List;
import java.util.Random;

/**
 * The random choices for one patient. {@link Random} produces the same sequence for the same
 * seed on every Java version, so a dataset can be reproduced.
 */
final class SeededChoices {

    private final Random random;

    /** Mixes the two numbers so that neighbouring patients get unrelated sequences. */
    SeededChoices(long seed, long patientNumber) {
        long mixed = seed + patientNumber * 0x9E3779B97F4A7C15L;
        mixed = (mixed ^ (mixed >>> 30)) * 0xBF58476D1CE4E5B9L;
        mixed = (mixed ^ (mixed >>> 27)) * 0x94D049BB133111EBL;
        random = new Random(mixed ^ (mixed >>> 31));
    }

    /** A whole number from {@code from} to {@code to}, both included. */
    int between(int from, int to) {
        return from + random.nextInt(to - from + 1);
    }

    double between(double from, double to) {
        return from + random.nextDouble() * (to - from);
    }

    boolean chance(int percent) {
        return random.nextInt(100) < percent;
    }

    <T> T oneOf(List<T> options) {
        return options.get(random.nextInt(options.size()));
    }
}
