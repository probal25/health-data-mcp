package ws.probal.healthdata.mcp.http;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class SlidingWindowLimiterTests {

    /** A clock the test moves. */
    private static final class MovingClock extends Clock {

        private Instant now = Instant.parse("2026-12-01T10:00:00Z");

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    private final MovingClock clock = new MovingClock();
    private final SlidingWindowLimiter limiter = new SlidingWindowLimiter(2, clock);

    @Test
    void allowsTheLimitInAnySixtySeconds() {
        assertThat(limiter.tryAcquire("a")).isEmpty();
        clock.advance(Duration.ofSeconds(40));
        assertThat(limiter.tryAcquire("a")).isEmpty();
        clock.advance(Duration.ofSeconds(10));

        assertThat(limiter.tryAcquire("a")).contains(Duration.ofSeconds(10));

        // The first event is now a minute old, the second is not.
        clock.advance(Duration.ofSeconds(10));
        assertThat(limiter.tryAcquire("a")).isEmpty();
        assertThat(limiter.tryAcquire("a")).contains(Duration.ofSeconds(40));
    }

    @Test
    void refusedEventsAreNotCounted() {
        limiter.tryAcquire("a");
        limiter.tryAcquire("a");
        for (int attempt = 0; attempt < 5; attempt++) {
            clock.advance(Duration.ofSeconds(11));
            assertThat(limiter.tryAcquire("a")).isPresent();
        }
        clock.advance(Duration.ofSeconds(5));

        assertThat(limiter.tryAcquire("a")).isEmpty();
    }

    @Test
    void eachKeyHasItsOwnAllowance() {
        limiter.tryAcquire("a");
        limiter.tryAcquire("a");

        assertThat(limiter.tryAcquire("b")).isEmpty();
    }
}
