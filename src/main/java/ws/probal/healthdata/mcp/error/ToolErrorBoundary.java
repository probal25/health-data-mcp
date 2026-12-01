package ws.probal.healthdata.mcp.error;

import java.util.UUID;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ws.probal.healthdata.application.access.PatientNotAccessibleException;
import ws.probal.healthdata.application.service.UnknownLabTestException;
import ws.probal.healthdata.domain.query.InvalidRequestException;

/**
 * Every tool that reads data runs inside this boundary. Spring AI would otherwise send the
 * messages of an exception and of its root cause to the client, and those can contain SQL,
 * connection details or data.
 */
@Component
public class ToolErrorBoundary {

    private static final Logger LOG = LoggerFactory.getLogger(ToolErrorBoundary.class);

    /** Enough to find a fault; guards against a chain of causes that loops. */
    private static final int MAX_CAUSES = 10;

    public <T> T call(String tool, Supplier<T> action) {
        try {
            return action.get();
        } catch (InvalidRequestException | PatientNotAccessibleException expected) {
            throw new ToolFailure(expected.getMessage());
        } catch (UnknownLabTestException unknown) {
            throw new ToolFailure(unknown.getMessage()
                    + ". Use list_lab_tests to see the available codes.");
        } catch (RuntimeException unexpected) {
            String reference = UUID.randomUUID().toString();
            LOG.error("Tool {} failed, reference {}:{}", tool, reference, describe(unexpected));
            throw new ToolFailure("The request could not be completed. Reference: " + reference);
        }
    }

    /** Exception types and where they were thrown. Messages are left out: they may hold data. */
    private static String describe(Throwable failure) {
        StringBuilder text = new StringBuilder();
        Throwable cause = failure;
        for (int depth = 0; cause != null && depth < MAX_CAUSES; depth++) {
            text.append(System.lineSeparator())
                    .append(depth == 0 ? "" : "Caused by: ")
                    .append(cause.getClass().getName());
            for (StackTraceElement frame : cause.getStackTrace()) {
                text.append(System.lineSeparator()).append("\tat ").append(frame);
            }
            cause = cause.getCause();
        }
        return text.toString();
    }
}
