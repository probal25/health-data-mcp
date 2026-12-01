package ws.probal.healthdata.auth;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.core.Authentication;

/**
 * Locks a user for a while after several wrong passwords in a row, so that passwords cannot
 * be guessed quickly. Kept in memory: a restart forgets it. Attempts while a user is locked
 * are refused without being counted, so the lock ends at its first time.
 */
class LoginLockout {

    private static final Logger LOG = LoggerFactory.getLogger(LoginLockout.class);

    private final Set<String> users;
    private final AuthProperties.Lockout limits;
    private final Clock clock;
    private final Map<String, Integer> failures = new HashMap<>();
    private final Map<String, Instant> lockedUntil = new HashMap<>();

    /** @param users names in lower case; attempts with other names are not remembered */
    LoginLockout(Set<String> users, AuthProperties.Lockout limits, Clock clock) {
        this.users = Set.copyOf(users);
        this.limits = limits;
        this.clock = clock;
    }

    synchronized boolean isLocked(String name) {
        String user = key(name);
        Instant until = lockedUntil.get(user);
        if (until == null) {
            return false;
        }
        if (clock.instant().isBefore(until)) {
            return true;
        }
        lockedUntil.remove(user);
        return false;
    }

    @EventListener
    void wrongPassword(AuthenticationFailureBadCredentialsEvent event) {
        failed(event.getAuthentication().getName());
    }

    @EventListener
    void signedIn(AuthenticationSuccessEvent event) {
        Authentication authentication = event.getAuthentication();
        // Only a password counts. Other successes, of the client for example, do not.
        if (authentication instanceof UsernamePasswordAuthenticationToken) {
            succeeded(authentication.getName());
        }
    }

    synchronized void failed(String name) {
        String user = key(name);
        if (!users.contains(user) || isLocked(user)) {
            return;
        }
        if (failures.merge(user, 1, Integer::sum) >= limits.maxFailures()) {
            failures.remove(user);
            lockedUntil.put(user, clock.instant().plus(limits.duration()));
            LOG.warn("Locked {} for {} seconds after {} wrong passwords", user,
                    limits.duration().toSeconds(), limits.maxFailures());
        }
    }

    synchronized void succeeded(String name) {
        failures.remove(key(name));
    }

    /** Names are matched ignoring case, as the user lookup does. */
    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
