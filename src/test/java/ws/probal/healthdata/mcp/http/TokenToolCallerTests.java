package ws.probal.healthdata.mcp.http;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** The caller comes from a verified token or not at all. */
class TokenToolCallerTests {

    private final TokenToolCaller caller = new TokenToolCaller();

    @AfterEach
    void signOut() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void isTheSubjectOfTheToken() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("clinician-a").build();
        SecurityContextHolder.getContext()
                .setAuthentication(new JwtAuthenticationToken(jwt, List.of()));

        assertThat(caller.current().id()).isEqualTo("clinician-a");
    }

    @Test
    void failsWithoutAuthentication() {
        assertThatThrownBy(caller::current).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void failsForAnyOtherKindOfAuthentication() {
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated("someone", null, List.of()));

        assertThatThrownBy(caller::current).isInstanceOf(IllegalStateException.class);
    }
}
