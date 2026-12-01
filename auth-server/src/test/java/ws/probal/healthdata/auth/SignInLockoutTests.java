package ws.probal.healthdata.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;

/** The lock as a browser meets it, against the running server. */
@ExtendWith(OutputCaptureExtension.class)
@TestPropertySource(properties = "healthdata.auth.lockout.max-failures=3")
// A lock outlives a test, so each one starts a fresh server.
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class SignInLockoutTests extends SignInTest {

    private boolean signsIn(String user, String password) throws Exception {
        browser = newBrowser();
        return signIn(user, password, authorization()).containsKey("code");
    }

    @Test
    void theRightPasswordIsRefusedAfterTooManyWrongOnes(CapturedOutput output) throws Exception {
        for (int attempt = 0; attempt < 3; attempt++) {
            assertThat(signsIn("clinician-a", "wrong-password")).isFalse();
        }

        assertThat(signsIn("clinician-a", "test-only-a")).isFalse();
        assertThat(signsIn("clinician-b", "test-only-b")).isTrue();
        assertThat(output).containsOnlyOnce("Locked clinician-a for 300 seconds")
                .doesNotContain("wrong-password", "test-only-a");
    }

    @Test
    void aSuccessfulSignInStartsTheCountAgain() throws Exception {
        for (int round = 0; round < 2; round++) {
            assertThat(signsIn("clinician-a", "wrong-password")).isFalse();
            assertThat(signsIn("clinician-a", "wrong-password")).isFalse();
            assertThat(signsIn("clinician-a", "test-only-a")).isTrue();
        }
    }

    @Test
    void otherSpellingsOfTheNameDoNotAvoidTheLock() throws Exception {
        assertThat(signsIn("Clinician-A", "wrong-password")).isFalse();
        assertThat(signsIn("CLINICIAN-A", "wrong-password")).isFalse();
        assertThat(signsIn("clinician-A", "wrong-password")).isFalse();

        assertThat(signsIn("clinician-a", "test-only-a")).isFalse();
    }

    @Test
    void aLockedUserSeesTheSameAnswerAsAWrongPassword() throws Exception {
        String wrong = errorPage("clinician-a", "wrong-password");
        errorPage("clinician-a", "wrong-password");
        errorPage("clinician-a", "wrong-password");

        assertThat(errorPage("clinician-a", "test-only-a")).isEqualTo(wrong);
    }

    /** The page after a refused sign-in, without the values that differ on every visit. */
    private String errorPage(String user, String password) throws Exception {
        browser = newBrowser();
        return afterRefusal(user, password, authorization())
                .replaceAll("value=\"[^\"]*\"", "value=\"\"");
    }
}
