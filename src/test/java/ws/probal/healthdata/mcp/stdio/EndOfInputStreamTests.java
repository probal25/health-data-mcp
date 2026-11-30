package ws.probal.healthdata.mcp.stdio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

class EndOfInputStreamTests {

    private final AtomicInteger ends = new AtomicInteger();

    @Test
    void passesInputThroughAndReportsItsEndOnce() throws IOException {
        InputStream in = watch(new ByteArrayInputStream(new byte[] {1, 2, 3}));

        assertThat(in.read()).isEqualTo(1);
        assertThat(in.read(new byte[8])).isEqualTo(2);
        assertThat(ends).hasValue(0);

        assertThat(in.read(new byte[8])).isEqualTo(-1);
        assertThat(in.read()).isEqualTo(-1);
        assertThat(ends).hasValue(1);
    }

    @Test
    void aFailedReadAlsoEndsTheInput() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("broken pipe");
            }
        };

        assertThatThrownBy(() -> watch(broken).read()).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> watch(broken).read(new byte[8]))
                .isInstanceOf(IOException.class);
        assertThat(ends).hasValue(2);
    }

    private InputStream watch(InputStream in) {
        return new EndOfInputStream(in, ends::incrementAndGet);
    }
}
