package ws.probal.healthdata.mcp.stdio;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.transport.StdioMcpTransport;
import tools.jackson.databind.json.JsonMapper;

/** Wires the STDIO session in the {@code stdio} profile; see {@code application-stdio.yaml}. */
@Configuration(proxyBeanMethods = false)
@Profile("stdio")
class StdioConfiguration {

    /**
     * The other profiles connect with roles that can change the database. The check runs before
     * any bean is created, so nothing is migrated or loaded first.
     */
    @Bean
    static BeanFactoryPostProcessor stdioProfileCombinationCheck(Environment environment) {
        return beanFactory -> {
            if (environment.acceptsProfiles(Profiles.of("migrate | load"))) {
                throw new IllegalStateException(
                        "The stdio profile cannot be combined with the migrate or load profile");
            }
        };
    }

    @Bean
    StdioSessionLifecycle stdioSessionLifecycle(ConfigurableApplicationContext context) {
        return new StdioSessionLifecycle(context);
    }

    /** Replaces the transport of Spring AI, to learn when standard input ends. */
    @Bean
    StdioMcpTransport mcpStdioTransport(McpServer server,
            @Qualifier("mcpServerJsonMapper") JsonMapper jsonMapper,
            StdioSessionLifecycle session) {
        return new StdioMcpTransport(server, new JacksonMcpJsonMapper(jsonMapper),
                new EndOfInputStream(System.in, session::inputEnded), System.out);
    }
}
