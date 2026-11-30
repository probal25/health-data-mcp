package ws.probal.healthdata.mcp.tool;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import ws.probal.healthdata.application.service.HealthService;

class HealthToolTests {

    @ParameterizedTest
    @CsvSource({"true, UP", "false, DOWN"})
    void mapsTheDatabaseCheck(boolean reachable, HealthStatus.State expected) {
        HealthService service = mock(HealthService.class);
        when(service.databaseReachable()).thenReturn(reachable);

        assertThat(new HealthTool(service).checkHealth())
                .isEqualTo(new HealthStatus(expected, expected));
    }
}
