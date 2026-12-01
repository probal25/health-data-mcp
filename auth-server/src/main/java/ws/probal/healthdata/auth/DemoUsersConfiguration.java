package ws.probal.healthdata.auth;

import java.time.Clock;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/**
 * The invented users who can sign in, kept in memory with hashed passwords. A user locked by
 * {@link LoginLockout} is refused even with the right password.
 */
@Configuration(proxyBeanMethods = false)
class DemoUsersConfiguration {

    @Bean
    LoginLockout loginLockout(AuthProperties settings) {
        Set<String> users = settings.users().keySet().stream()
                .map(name -> name.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        return new LoginLockout(users, settings.lockout(), Clock.systemUTC());
    }

    @Bean
    UserDetailsService demoUsers(AuthProperties settings, LoginLockout lockout) {
        PasswordEncoder encoder = PasswordEncoderFactories.createDelegatingPasswordEncoder();
        List<UserDetails> users = settings.users().entrySet().stream()
                .map(user -> {
                    if (user.getValue() == null || user.getValue().isBlank()) {
                        throw new IllegalStateException("No password for " + user.getKey()
                                + ". Set it in .env, see .env.example");
                    }
                    return User.withUsername(user.getKey())
                            .password(encoder.encode(user.getValue()))
                            .roles("USER")
                            .build();
                })
                .toList();
        InMemoryUserDetailsManager known = new InMemoryUserDetailsManager(users);
        return name -> {
            UserDetails user = known.loadUserByUsername(name);
            return User.withUserDetails(user)
                    .accountLocked(lockout.isLocked(user.getUsername()))
                    .build();
        };
    }
}
