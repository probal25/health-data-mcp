package ws.probal.healthdata.mcp.http;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Allows each key a number of events in any 60 seconds. Kept in memory, so it covers one
 * server and starts again with it. Keys are signed-in users, so there are few.
 */
class SlidingWindowLimiter {

    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final int limit;
    private final Clock clock;
    private final Map<String, Deque<Instant>> events = new ConcurrentHashMap<>();

    SlidingWindowLimiter(int limit, Clock clock) {
        this.limit = limit;
        this.clock = clock;
    }

    /**
     * Counts one event, unless the key has used its allowance.
     *
     * @return empty when allowed, otherwise how long until the next event is allowed
     */
    Optional<Duration> tryAcquire(String key) {
        Deque<Instant> times = events.computeIfAbsent(key, unused -> new ArrayDeque<>());
        synchronized (times) {
            Instant now = clock.instant();
            while (!times.isEmpty() && !times.peekFirst().isAfter(now.minus(WINDOW))) {
                times.removeFirst();
            }
            if (times.size() >= limit) {
                return Optional.of(Duration.between(now, times.peekFirst().plus(WINDOW)));
            }
            times.addLast(now);
            return Optional.empty();
        }
    }
}
