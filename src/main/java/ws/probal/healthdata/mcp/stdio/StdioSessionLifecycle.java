package ws.probal.healthdata.mcp.stdio;

import java.util.concurrent.CountDownLatch;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.SmartLifecycle;

/**
 * Keeps the process running while the client's input is open, and closes the application when it
 * ends. The transport reads on daemon threads, which alone would not keep the process alive.
 */
final class StdioSessionLifecycle
        implements SmartLifecycle, ApplicationListener<ApplicationReadyEvent> {

    private final ConfigurableApplicationContext context;
    private final CountDownLatch inputEnded = new CountDownLatch(1);
    private final CountDownLatch ready = new CountDownLatch(1);
    private volatile Thread session;

    StdioSessionLifecycle(ConfigurableApplicationContext context) {
        this.context = context;
    }

    void inputEnded() {
        inputEnded.countDown();
    }

    @Override
    public void onApplicationEvent(ApplicationReadyEvent event) {
        ready.countDown();
    }

    @Override
    public void start() {
        Thread thread = new Thread(this::closeWhenInputEnds, "mcp-stdio-session");
        thread.setDaemon(false);
        session = thread;
        thread.start();
    }

    /** Releases the process when the application closes for another reason, such as a failure. */
    @Override
    public void stop() {
        Thread thread = session;
        session = null;
        if (thread != null && thread != Thread.currentThread()) {
            thread.interrupt();
        }
    }

    @Override
    public boolean isRunning() {
        return session != null;
    }

    private void closeWhenInputEnds() {
        try {
            inputEnded.await();
            // Closing during startup would make the remaining startup steps fail.
            ready.await();
            context.close();
        } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
        }
    }
}
