package ws.probal.healthdata.application.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class HealthServiceTests {

    @Test
    void reportsWhatTheDatabaseCheckFinds() {
        assertThat(new HealthService(() -> true).databaseReachable()).isTrue();
        assertThat(new HealthService(() -> false).databaseReachable()).isFalse();
    }
}
