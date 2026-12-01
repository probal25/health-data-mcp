package ws.probal.healthdata.auth;

import java.util.List;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.server.authorization.token.JwtEncodingContext;
import org.springframework.security.oauth2.server.authorization.token.OAuth2TokenCustomizer;

/** Names the MCP server as the audience of every token, so no other server should accept it. */
@Configuration(proxyBeanMethods = false)
class TokenAudienceConfiguration {

    @Bean
    OAuth2TokenCustomizer<JwtEncodingContext> mcpAudience(AuthProperties settings) {
        return context -> context.getClaims().audience(List.of(settings.resource()));
    }
}
