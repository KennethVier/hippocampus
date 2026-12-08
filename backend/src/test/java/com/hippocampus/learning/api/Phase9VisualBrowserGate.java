package com.hippocampus.learning.api;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.password.PasswordEncoder;
import com.hippocampus.testing.PostgresIntegrationTestSupport;
import com.hippocampus.testing.security.OwnershipTestUser;
import static org.assertj.core.api.Assertions.assertThat;

class Phase9VisualBrowserGate extends PostgresIntegrationTestSupport {
    @TempDir Path storage;

    @Test
    void chromiumInspectsGradesRetriesAndIsolatesAnOwnedFigure() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true",
                "--hippocampus.security.cors.allowed-origins=http://127.0.0.1:4173")) {
            var s = Phase9Scenario.create(context);
            UUID material = s.existingAtlas();
            runBrowser(s, material);
            s.assertEvidence();
        }
    }

    static void runBrowser(Phase9Scenario s, UUID material) throws Exception {
        Path output = Path.of("target", "phase9-playwright.log").toAbsolutePath();
        var command = new ProcessBuilder("node","node_modules/@playwright/test/cli.js","test",
                "--config=playwright.phase9.config.ts").directory(Path.of("../frontend").toFile())
                .redirectErrorStream(true).redirectOutput(output.toFile());
        var env = command.environment();
        env.put("VITE_API_BASE_URL","http://127.0.0.1:" + s.context().getEnvironment().getRequiredProperty("local.server.port"));
        env.put("PHASE9_TOPIC",s.scope().topicId().toString());
        env.put("PHASE9_MATERIAL",material.toString());
        env.put("PHASE9_STUDENT",s.scope().user().email());
        env.put("PHASE9_PASSWORD",credential(s,s.scope().user()));
        env.put("PHASE9_OTHER",s.other().email());
        env.put("PHASE9_OTHER_PASSWORD",credential(s,s.other()));
        var browser = command.start();
        try {
            assertThat(browser.waitFor(3, TimeUnit.MINUTES)).isTrue();
            assertThat(browser.exitValue()).as("Chromium output%n%s", Files.readString(output)).isZero();
        } finally {
            if (browser.isAlive()) {
                browser.descendants().forEach(ProcessHandle::destroyForcibly);
                browser.destroyForcibly();
            }
        }
    }

    private static String credential(Phase9Scenario s, OwnershipTestUser user) {
        var password = UUID.randomUUID().toString();
        var hash = s.context().getBean(PasswordEncoder.class).encode(password);
        s.jdbc().sql("INSERT INTO user_password_credentials(user_id,password_hash,created_at,updated_at) VALUES (?,?,now(),now())")
                .params(user.userId(),hash).update();
        return password;
    }
}
