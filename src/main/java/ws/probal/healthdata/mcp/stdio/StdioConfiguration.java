package ws.probal.healthdata.mcp.stdio;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import io.modelcontextprotocol.json.jackson3.JacksonMcpJsonMapper;
import io.modelcontextprotocol.modern.server.McpServer;
import io.modelcontextprotocol.modern.server.transport.StdioMcpTransport;
import tools.jackson.databind.json.JsonMapper;

/** Wires the STDIO session in the {@code stdio} profile; see {@code application-stdio.yaml}. */
@Configuration(proxyBeanMethods = false)
@Profile("stdio")
class StdioConfiguration {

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
