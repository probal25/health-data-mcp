package ws.probal.healthdata.domain.query;

import java.util.List;

/**
 * A list cut at a limit.
 *
 * @param truncated more records exist than are listed
 */
public record Bounded<T>(List<T> items, boolean truncated) {

    public Bounded {
        items = List.copyOf(items);
    }

    /** Cuts rows fetched with one more than the limit, so that extra row reveals truncation. */
    public static <T> Bounded<T> of(List<T> fetched, ResultLimit limit) {
        boolean truncated = fetched.size() > limit.value();
        return new Bounded<>(truncated ? fetched.subList(0, limit.value()) : fetched, truncated);
    }
}
