package ws.probal.healthdata.mcp.error;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import ws.probal.healthdata.application.access.PatientNotAccessibleException;
import ws.probal.healthdata.application.service.UnknownLabTestException;
import ws.probal.healthdata.domain.query.InvalidRequestException;

@ExtendWith(OutputCaptureExtension.class)
class ToolErrorBoundaryTests {

    private final ToolErrorBoundary boundary = new ToolErrorBoundary();

    private Throwable failureOf(RuntimeException thrown) {
        Supplier<Object> action = () -> {
            throw thrown;
        };
        return catchThrowable(
                () -> boundary.call("some_tool", action));
    }

    @Test
    void passesTheResultThrough() {
        assertThat(boundary.call("some_tool", () -> "result")).isEqualTo("result");
    }

    @Test
    void showsWhyARequestIsInvalid() {
        assertThat(failureOf(new InvalidRequestException("limit must be between 1 and 100")))
                .isInstanceOf(ToolFailure.class)
                .hasMessage("limit must be between 1 and 100")
                .hasNoCause();
    }

    @Test
    void saysOnlyThatThePatientIsNotAccessible() {
        assertThat(failureOf(new PatientNotAccessibleException()))
                .isInstanceOf(ToolFailure.class)
                .hasMessage("Patient not found or not accessible")
                .hasNoCause();
    }

    @Test
    void pointsToTheTestListForAnUnknownCode() {
        assertThat(failureOf(new UnknownLabTestException("99999-9")))
                .isInstanceOf(ToolFailure.class)
                .hasMessage("Unknown lab test: 99999-9. Use list_lab_tests to see the available "
                        + "codes.")
                .hasNoCause();
    }

    @Test
    void hidesAnUnexpectedFailureAndLogsItWithoutMessages(CapturedOutput output) {
        Throwable failure = failureOf(new IllegalStateException("SELECT secret-outer",
                new IllegalArgumentException("secret-inner")));

        assertThat(failure).isInstanceOf(ToolFailure.class).hasNoCause();
        assertThat(failure.getMessage())
                .matches("The request could not be completed\\. Reference: [0-9a-f-]{36}");
        String reference = failure.getMessage().substring(failure.getMessage().length() - 36);
        assertThat(output)
                .contains(reference, "some_tool", "java.lang.IllegalStateException",
                        "Caused by: java.lang.IllegalArgumentException",
                        ToolErrorBoundaryTests.class.getName())
                .doesNotContain("secret");
    }

    @Test
    void survivesCausesThatLoop() {
        var first = new IllegalStateException();
        var second = new IllegalStateException(first);
        first.initCause(second);

        assertThatThrownBy(() -> boundary.call("some_tool", () -> {
            throw first;
        })).isInstanceOf(ToolFailure.class);
    }
}
