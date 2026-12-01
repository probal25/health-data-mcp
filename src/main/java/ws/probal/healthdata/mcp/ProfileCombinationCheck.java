package ws.probal.healthdata.mcp;

import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

/**
 * Refuses profiles that must not run together. The check runs before any bean is created,
 * so nothing is migrated or loaded first.
 */
@Configuration(proxyBeanMethods = false)
class ProfileCombinationCheck {

    @Bean
    static BeanFactoryPostProcessor serverProfileCombinationCheck(Environment environment) {
        return beanFactory -> {
            // The other profiles connect with roles that can change the database.
            if (environment.acceptsProfiles(Profiles.of("(stdio | http) & (migrate | load)"))) {
                throw new IllegalStateException("The stdio and http profiles cannot be "
                        + "combined with the migrate or load profile");
            }
            // One route has no sign-in, so the two must not share a process.
            if (environment.acceptsProfiles(Profiles.of("stdio & http"))) {
                throw new IllegalStateException(
                        "The stdio and http profiles cannot be combined");
            }
        };
    }
}
