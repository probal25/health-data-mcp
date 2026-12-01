package ws.probal.healthdata.auth;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;

/** The invented users who can sign in, kept in memory with hashed passwords. */
@Configuration(proxyBeanMethods = false)
class DemoUsersConfiguration {

    @Bean
    UserDetailsService demoUsers(AuthProperties settings) {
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
        return new InMemoryUserDetailsManager(users);
    }
}
