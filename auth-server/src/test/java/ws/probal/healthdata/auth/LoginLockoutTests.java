package ws.probal.healthdata.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Set;

import org.junit.jupiter.api.Test;

/** When wrong passwords lock a user, and when the lock ends. */
class LoginLockoutTests {

    /** A clock that moves only when the test says so. */
    private static final class TestClock extends Clock {

        private Instant now = Instant.parse("2026-12-01T10:00:00Z");

        void forward(Duration time) {
            now = now.plus(time);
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

    private final TestClock clock = new TestClock();
    private final LoginLockout lockout = new LoginLockout(Set.of("clinician-a", "clinician-b"),
            new AuthProperties.Lockout(3, Duration.ofMinutes(5)), clock);

    private void fail(String user, int times) {
        for (int attempt = 0; attempt < times; attempt++) {
            lockout.failed(user);
        }
    }

    @Test
    void locksAtTheLimitAndNotBefore() {
        fail("clinician-a", 2);
        assertThat(lockout.isLocked("clinician-a")).isFalse();

        fail("clinician-a", 1);
        assertThat(lockout.isLocked("clinician-a")).isTrue();
    }

    @Test
    void locksOnlyThatUser() {
        fail("clinician-a", 3);

        assertThat(lockout.isLocked("clinician-b")).isFalse();
    }

    @Test
    void endsAfterTheTimeAndCountsFromZeroAgain() {
        fail("clinician-a", 3);
        clock.forward(Duration.ofMinutes(5).minusSeconds(1));
        assertThat(lockout.isLocked("clinician-a")).isTrue();

        clock.forward(Duration.ofSeconds(1));
        assertThat(lockout.isLocked("clinician-a")).isFalse();
        fail("clinician-a", 2);
        assertThat(lockout.isLocked("clinician-a")).isFalse();
    }

    @Test
    void attemptsWhileLockedDoNotExtendTheLock() {
        fail("clinician-a", 3);
        clock.forward(Duration.ofMinutes(4));
        fail("clinician-a", 10);

        clock.forward(Duration.ofMinutes(1));

        assertThat(lockout.isLocked("clinician-a")).isFalse();
    }

    @Test
    void aSuccessStartsTheCountAgain() {
        fail("clinician-a", 2);
        lockout.succeeded("clinician-a");
        fail("clinician-a", 2);

        assertThat(lockout.isLocked("clinician-a")).isFalse();
    }

    @Test
    void countsANameWrittenInAnyCaseAsOneUser() {
        fail("Clinician-A", 1);
        fail("CLINICIAN-A", 1);
        fail("clinician-a", 1);

        assertThat(lockout.isLocked("clinician-a")).isTrue();
        assertThat(lockout.isLocked("Clinician-A")).isTrue();
    }

    @Test
    void doesNotRememberUnknownNames() {
        fail("somebody-else", 10);

        assertThat(lockout.isLocked("somebody-else")).isFalse();
    }

    @Test
    void needsAPositiveLimitAndTime() {
        assertThatThrownBy(() -> new AuthProperties.Lockout(0, Duration.ofMinutes(5)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AuthProperties.Lockout(3, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
