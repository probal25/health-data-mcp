package ws.probal.healthdata.loader.run;

import java.time.Clock;

import javax.sql.DataSource;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

/** Creates the loader only in the {@code load} profile; see {@code application-load.yaml}. */
@Configuration(proxyBeanMethods = false)
@Profile("load")
@EnableConfigurationProperties(LoaderProperties.class)
class LoaderConfiguration {

    @Bean
    LoadRunner loadRunner(Clock clock, DataSource dataSource, LoaderProperties settings) {
        return new LoadRunner(new DatasetAssembler(clock), new SyntheticDataLoader(dataSource),
                settings);
    }
}
