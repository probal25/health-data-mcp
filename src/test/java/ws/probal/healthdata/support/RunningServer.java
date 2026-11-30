package ws.probal.healthdata.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/**
 * The server as a process with raw access to its streams, to check what a client library would
 * hide: everything written to standard output, and how the process ends.
 */
public final class RunningServer implements AutoCloseable {

    private static final Duration PATIENCE = Duration.ofSeconds(60);

    private final Process process;
    private final Writer input;
    private final List<String> output = new ArrayList<>();
    private final BlockingQueue<String> unread = new LinkedBlockingQueue<>();
    private final StringBuffer errors = new StringBuffer();
    private final Thread outputReader;
    private final Thread errorReader;

    private RunningServer(Process process) {
        this.process = process;
        this.input = process.outputWriter(StandardCharsets.UTF_8);
        this.outputReader = follow(process.getInputStream(), line -> {
            synchronized (output) {
                output.add(line);
            }
            unread.add(line);
        });
        this.errorReader = follow(process.getErrorStream(),
                line -> errors.append(line).append('\n'));
    }

    public static RunningServer start(String jdbcUrl) throws IOException {
        List<String> command = ServerCommand.arguments(jdbcUrl);
        command.addFirst(ServerCommand.java());
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.environment().putAll(ServerCommand.environment());
        return new RunningServer(builder.start());
    }

    public void send(String line) throws IOException {
        input.write(line + "\n");
        input.flush();
    }

    public String nextLine() throws InterruptedException {
        String line = unread.poll(PATIENCE.toSeconds(), TimeUnit.SECONDS);
        assertThat(line).as("a response; standard error was:%n%s", errors).isNotNull();
        return line;
    }

    public void closeInput() throws IOException {
        input.close();
    }

    /** Waits for the process to end and its streams to be read completely. */
    public int exitCode() throws InterruptedException {
        assertThat(process.waitFor(PATIENCE.toSeconds(), TimeUnit.SECONDS))
                .as("the process ended; standard error was:%n%s", errors).isTrue();
        outputReader.join();
        errorReader.join();
        return process.exitValue();
    }

    public boolean isAlive() {
        return process.isAlive();
    }

    /** Every line written to standard output so far. */
    public List<String> output() {
        synchronized (output) {
            return List.copyOf(output);
        }
    }

    public String errors() {
        return errors.toString();
    }

    @Override
    public void close() {
        process.destroyForcibly();
    }

    private static Thread follow(InputStream stream, java.util.function.Consumer<String> consumer) {
        return Thread.ofPlatform().daemon().start(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                reader.lines().forEach(consumer);
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        });
    }
}
