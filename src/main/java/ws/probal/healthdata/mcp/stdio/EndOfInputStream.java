package ws.probal.healthdata.mcp.stdio;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicBoolean;

/** Reports, once, that no more input can be read: at end of input or when reading fails. */
final class EndOfInputStream extends FilterInputStream {

    private final Runnable onEnd;
    private final AtomicBoolean ended = new AtomicBoolean();

    EndOfInputStream(InputStream in, Runnable onEnd) {
        super(in);
        this.onEnd = onEnd;
    }

    @Override
    public int read() throws IOException {
        try {
            return report(super.read());
        } catch (IOException failure) {
            end();
            throw failure;
        }
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        try {
            return report(super.read(buffer, offset, length));
        } catch (IOException failure) {
            end();
            throw failure;
        }
    }

    private int report(int result) {
        if (result < 0) {
            end();
        }
        return result;
    }

    private void end() {
        if (ended.compareAndSet(false, true)) {
            onEnd.run();
        }
    }
}
