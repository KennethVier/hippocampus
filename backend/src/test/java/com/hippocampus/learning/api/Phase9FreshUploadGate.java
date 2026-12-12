package com.hippocampus.learning.api;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.UUID;
import static com.hippocampus.testing.security.OwnershipAssertions.notFoundWithoutForeignData;
import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hippocampus.materials.application.ClaimNextProcessingJob;
import com.hippocampus.materials.application.ExecuteClaimedProcessingJob;
import com.hippocampus.testing.PostgresIntegrationTestSupport;
import static org.assertj.core.api.Assertions.assertThat;

/** Requires a naturally activated uploaded source. Approval follows indexing and activation. */
class Phase9FreshUploadGate extends PostgresIntegrationTestSupport {
    @TempDir Path storage;

    @Test
    void uploadedAndIngestedAtlasBecomesAnAuthorizedVisualMission() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true",
                "--hippocampus.security.cors.allowed-origins=http://127.0.0.1:4173")) {
            var s = Phase9Scenario.create(context);
            var material = s.uploadAndProcess();
            for (int i = 0; i < 2; i++) {
                var job = context.getBean(ClaimNextProcessingJob.class).execute("phase9-activation");
                if (job.isEmpty()) break;
                context.getBean(ExecuteClaimedProcessingJob.class).execute(job.orElseThrow());
            }
            var stages = s.jdbc().sql("""
                    SELECT j.job_type || '=' || j.status FROM processing_jobs j
                    JOIN material_versions mv ON mv.id=j.material_version_id
                    WHERE mv.material_id=? ORDER BY j.created_at, j.job_type
                    """).param(material).query(String.class).list();
            assertThat(s.jdbc().sql("SELECT active_version_id IS NOT NULL AND status IN ('READY','PARTIALLY_READY') FROM materials WHERE id=?")
                    .param(material).query(Boolean.class).single())
                    .as("Production indexing and activation made the uploaded atlas eligible for Study Missions after %s", stages).isTrue();
            assertThat(s.jdbc().sql("SELECT count(*) FROM current_figure_approvals WHERE material_id=?")
                    .param(material).query(Integer.class).single()).isZero();
            UUID version = s.jdbc().sql("SELECT active_version_id FROM materials WHERE id=?")
                    .param(material).query(UUID.class).single();
            String path = "/api/materials/" + material + "/versions/";
            s.mvc().perform(get(path + version).with(authenticatedAs(s.scope().user())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.figures").value(false))
                    .andExpect(jsonPath("$.storageKey").doesNotExist());
            s.mvc().perform(get(path + version + "/original").with(authenticatedAs(s.scope().user())))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control", "private, no-store"))
                    .andExpect(content().contentType("application/pdf"))
                    .andExpect(content().bytes(Files.readAllBytes(Phase9Scenario.ATLAS.resolve("source-atlas.pdf"))));
            s.mvc().perform(get(path + version + "/original").with(authenticatedAs(s.other())))
                    .andExpect(notFoundWithoutForeignData("%PDF", "source-atlas.pdf"));
            s.mvc().perform(get(path + UUID.randomUUID() + "/original").with(authenticatedAs(s.scope().user())))
                    .andExpect(notFoundWithoutForeignData("%PDF", "source-atlas.pdf"));
            s.operator().approve(s.review(material, 1, Phase9FixtureConfiguration.TARGET));
            Phase9VisualBrowserGate.runBrowser(s, material);
            s.assertEvidence();
        }
    }
}
