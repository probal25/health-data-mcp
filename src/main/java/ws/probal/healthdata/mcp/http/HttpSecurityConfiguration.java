package ws.probal.healthdata.mcp.http;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.AuthorizationFilter;

/**
 * Every request needs a valid token with the read scope. Issuer, audience and expiry are
 * checked as configured in {@code application-http.yaml}. The MCP transport itself refuses
 * requests with an {@code Origin} header, which only browsers send.
 */
@Configuration(proxyBeanMethods = false)
@Profile("http")
@EnableConfigurationProperties(HttpProperties.class)
class HttpSecurityConfiguration {

    static final String READ_SCOPE = "health.read";

    @Bean
    SecurityFilterChain mcpSecurity(HttpSecurity http, HttpProperties settings, Clock clock)
            throws Exception {
        return http
                .authorizeHttpRequests(requests -> requests
                        .anyRequest().hasAuthority("SCOPE_" + READ_SCOPE))
                // The metadata tells a client where to sign in (RFC 9728). It is public.
                .oauth2ResourceServer(server -> server
                        .jwt(Customizer.withDefaults())
                        .protectedResourceMetadata(metadata -> metadata
                                .protectedResourceMetadataCustomizer(document -> document
                                        .resource(settings.resource())
                                        .authorizationServer(settings.issuer())
                                        .scope(READ_SCOPE))))
                .sessionManagement(sessions -> sessions
                        .sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // No cookies are used, so a browser cannot be made to send credentials.
                .csrf(csrf -> csrf.disable())
                // After authorization, so refused requests use nobody's allowance.
                .addFilterAfter(new ToolCallRateLimitFilter(
                        new SlidingWindowLimiter(settings.toolCallsPerMinute(), clock)),
                        AuthorizationFilter.class)
                .build();
    }

    @Bean
    RefusedRequestLog refusedRequestLog() {
        return new RefusedRequestLog();
    }
}
