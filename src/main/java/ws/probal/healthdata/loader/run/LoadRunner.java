package ws.probal.healthdata.loader.run;

import java.time.Duration;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

/** Loads once at startup. A failure stops the application with an error. */
final class LoadRunner implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(LoadRunner.class);

    private final DatasetAssembler assembler;
    private final SyntheticDataLoader loader;
    private final LoaderProperties settings;

    LoadRunner(DatasetAssembler assembler, SyntheticDataLoader loader,
            LoaderProperties settings) {
        this.assembler = assembler;
        this.loader = loader;
        this.settings = settings;
    }

    @Override
    public void run(ApplicationArguments args) {
        long started = System.nanoTime();
        Map<String, Integer> rows = loader.load(assembler.assemble(settings));
        Duration taken = Duration.ofNanos(System.nanoTime() - started);
        log.info("Loaded the {} synthetic dataset as of {} (seed {}) in {} ms. Rows: {}",
                settings.size(), settings.asOfDate(), settings.seed(), taken.toMillis(), rows);
    }
}
