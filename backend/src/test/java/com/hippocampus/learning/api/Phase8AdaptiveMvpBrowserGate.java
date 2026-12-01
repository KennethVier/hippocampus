package com.hippocampus.learning.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.ReviewTestConfiguration;
import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.ReviewTestGeneration;
import com.hippocampus.testing.PostgresIntegrationTestSupport;
import com.hippocampus.testing.security.OwnershipTestUser;

/** Invoked explicitly by the quality workflow after frontend dependencies and Chromium are available. */
class Phase8AdaptiveMvpBrowserGate extends PostgresIntegrationTestSupport {

    @Test
    void browserCorrectsAnApplicationMissAndIsolatesTheNextSignedInStudent() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{ReviewTestConfiguration.class},
                "--hippocampus.learning.deterministic-pilot=true", "--server.address=127.0.0.1",
                "--hippocampus.security.cors.allowed-origins=http://127.0.0.1:4173")) {
            var scenario = Phase8AdaptiveMvpScenario.prepare(context);
            String studentPassword = UUID.randomUUID().toString();
            String otherPassword = UUID.randomUUID().toString();
            addCredential(scenario, scenario.scope().user(), studentPassword);
            addCredential(scenario, scenario.other(), otherPassword);
            context.getBean(ReviewTestGeneration.class).failNextPreparation();
            int port = context.getEnvironment().getRequiredProperty("local.server.port", Integer.class);

            Path browserOutput = Path.of("target", "phase8-playwright.log").toAbsolutePath();
            var playwright = new ProcessBuilder("node", "node_modules/@playwright/test/cli.js", "test",
                    "--config=playwright.phase8.config.ts")
                    .directory(Path.of("..", "frontend").toAbsolutePath().normalize().toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(browserOutput.toFile());
            var environment = playwright.environment();
            environment.put("VITE_API_BASE_URL", "http://127.0.0.1:" + port);
            environment.put("PHASE8_STUDENT_EMAIL", scenario.scope().user().email());
            environment.put("PHASE8_STUDENT_PASSWORD", studentPassword);
            environment.put("PHASE8_OTHER_EMAIL", scenario.other().email());
            environment.put("PHASE8_OTHER_PASSWORD", otherPassword);
            environment.put("PHASE8_REVIEW_ID", scenario.reviewId().toString());

            var browser = playwright.start();
            try {
                assertThat(browser.waitFor(3, TimeUnit.MINUTES)).as("Playwright browser gate completed").isTrue();
                assertThat(browser.exitValue()).as("Playwright browser gate output%n%s",
                        Files.readString(browserOutput)).isZero();
            } finally {
                if (browser.isAlive()) {
                    browser.descendants().forEach(ProcessHandle::destroyForcibly);
                    browser.destroyForcibly();
                }
            }
            scenario.assertCompletedAndAdapted();
        }
    }

    private static void addCredential(Phase8AdaptiveMvpScenario scenario, OwnershipTestUser user, String password) {
        String hash = scenario.context().getBean(PasswordEncoder.class).encode(password);
        scenario.jdbc().sql("""
                INSERT INTO user_password_credentials (user_id, password_hash, created_at, updated_at)
                VALUES (?, ?, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """).params(user.userId(), hash).update();
    }
}
