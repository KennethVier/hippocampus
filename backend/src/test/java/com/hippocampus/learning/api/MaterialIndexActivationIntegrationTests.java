package com.hippocampus.learning.api;

import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.context.ConfigurableApplicationContext;

import com.hippocampus.materials.application.ClaimNextProcessingJob;
import com.hippocampus.materials.application.ExecuteClaimedProcessingJob;
import com.hippocampus.materials.application.ProcessingJobOwnershipLostException;
import com.hippocampus.materials.domain.ClaimedProcessingJob;
import com.hippocampus.testing.PostgresIntegrationTestSupport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MaterialIndexActivationIntegrationTests extends PostgresIntegrationTestSupport {
    @TempDir Path storage;
    private ConfigurableApplicationContext context;
    private Phase9Scenario s;

    @BeforeEach void start() throws java.sql.SQLException {
        resetPostgresSchema();
        context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true");
        s = Phase9Scenario.create(context);
    }

    @AfterEach void stop() { if (context != null) context.close(); }

    private ClaimedProcessingJob claim(String stage, String worker) {
        var job = context.getBean(ClaimNextProcessingJob.class).execute(worker).orElseThrow();
        assertThat(job.jobType().name()).isEqualTo(stage);
        return job;
    }

    private void run(ClaimedProcessingJob job) {
        context.getBean(ExecuteClaimedProcessingJob.class).execute(job);
    }

    @Test void concurrentInitialActivationsPublishOneGenerationAndFenceReplays() throws Exception {
        s.uploadAndProcess();
        var first = claim("INDEX", "first");
        s.uploadAndProcess();
        var second = claim("INDEX", "second");
        run(first);
        run(second);
        var stale = claim("ACTIVATE", "stopped");
        s.jdbc().sql("UPDATE processing_jobs SET last_heartbeat_at=now()-interval '2 days' WHERE id=?")
                .param(stale.jobId()).update();
        var recovered = claim("ACTIVATE", "replacement");
        assertThat(recovered.jobId()).isEqualTo(stale.jobId());
        assertThat(recovered.attemptNumber()).isEqualTo(stale.attemptNumber()+1);
        assertThatThrownBy(() -> run(stale)).isInstanceOf(ProcessingJobOwnershipLostException.class);
        var other = claim("ACTIVATE", "other");
        var start = new CountDownLatch(1);
        try (var threads = Executors.newFixedThreadPool(2)) {
            var a = threads.submit(() -> { start.await(); run(recovered); return true; });
            var b = threads.submit(() -> { start.await(); run(other); return true; });
            start.countDown();
            a.get(15, TimeUnit.SECONDS);
            b.get(15, TimeUnit.SECONDS);
        }
        assertThatThrownBy(() -> run(recovered)).isInstanceOf(ProcessingJobOwnershipLostException.class);
        assertThat(s.jdbc().sql("SELECT count(*) FROM index_generations WHERE status='ACTIVE' AND activated_at IS NOT NULL")
                .query(Integer.class).single()).isEqualTo(1);
        assertThat(s.jdbc().sql("""
                SELECT count(*) FROM materials m JOIN material_versions mv ON mv.id=m.active_version_id
                JOIN index_generations g ON g.id=mv.indexed_generation_id AND g.status='ACTIVE'
                WHERE mv.activated_at IS NOT NULL AND m.status=mv.processing_status AND m.status IN ('READY','PARTIALLY_READY')
                """).query(Integer.class).single()).isEqualTo(2);
    }

    @Test void incompleteReplacementPreservesUsableParent() throws Exception {
        var parent = s.uploadAndProcess();
        var first = claim("INDEX", "old");
        run(first);
        run(claim("ACTIVATE", "old"));
        s.uploadAndProcess();
        var next = claim("INDEX", "new");
        // The upload endpoint creates new materials. Attach this staged version as a replacement fixture.
        s.jdbc().sql("UPDATE material_versions SET material_id=?, version_number=2 WHERE id=?")
                .params(parent,next.materialVersionId()).update();
        run(next);
        var activation = claim("ACTIVATE", "new");
        assertThat(s.jdbc().sql("SELECT status FROM materials WHERE id=?").param(parent).query(String.class).single())
                .isIn("READY", "PARTIALLY_READY");
        s.jdbc().sql("DELETE FROM chunk_embeddings WHERE chunk_id IN (SELECT id FROM chunks WHERE material_version_id=?)")
                .param(next.materialVersionId()).update();
        assertThatThrownBy(() -> run(activation)).isInstanceOf(IllegalStateException.class);
        assertThat(s.jdbc().sql("SELECT active_version_id FROM materials WHERE id=? AND status IN ('READY','PARTIALLY_READY')")
                .param(parent).query(UUID.class).single()).isEqualTo(first.materialVersionId());
        assertThat(s.jdbc().sql("SELECT processing_status FROM material_versions WHERE id=? AND activated_at IS NULL")
                .param(next.materialVersionId()).query(String.class).single()).isEqualTo("FAILED");
    }

    @Test void inconsistentCitationPreventsActivationAfterIndexing() throws Exception {
        s.uploadAndProcess();
        var index = claim("INDEX", "index");
        run(index);
        var activation = claim("ACTIVATE", "activation");
        s.jdbc().sql("""
                INSERT INTO source_references(id,material_id,material_version_id,chunk_id,document_node_id,
                                              page_number,display_label,created_at)
                SELECT ?,mv.material_id,mv.id,c.id,c.document_node_id,mv.page_count+1,'Invalid page',now()
                FROM material_versions mv JOIN chunks c ON c.material_version_id=mv.id WHERE mv.id=? LIMIT 1
                """).params(UUID.randomUUID(), activation.materialVersionId()).update();
        assertThatThrownBy(() -> run(activation)).isInstanceOf(IllegalStateException.class);
        assertThat(s.jdbc().sql("SELECT count(*) FROM materials WHERE active_version_id IS NOT NULL")
                .query(Integer.class).single()).isZero();
    }

    @Test void incompatibleGenerationFailsBeforeIndexPublication() throws Exception {
        s.uploadAndProcess();
        var job = claim("INDEX", "index");
        s.jdbc().sql("UPDATE index_generations SET chunking_version='other'").update();
        assertThatThrownBy(() -> run(job)).isInstanceOf(IllegalStateException.class);
        assertThat(s.jdbc().sql("SELECT count(*) FROM material_versions WHERE indexed_generation_id IS NOT NULL")
                .query(Integer.class).single()).isZero();
    }

    @Test void ownershipDeletionAndSupersedingVersionsFenceClaimedWork() throws Exception {
        var material = s.uploadAndProcess();
        run(claim("INDEX", "index"));
        var job = claim("ACTIVATE", "activate");
        s.jdbc().sql("UPDATE processing_jobs SET user_id=? WHERE id=?").params(s.other().userId(),job.jobId()).update();
        assertThatThrownBy(() -> run(job)).isInstanceOf(ProcessingJobOwnershipLostException.class);
        s.jdbc().sql("UPDATE processing_jobs SET user_id=? WHERE id=?").params(s.scope().user().userId(),job.jobId()).update();
        s.jdbc().sql("UPDATE materials SET status='DELETED' WHERE id=?").param(material).update();
        assertThatThrownBy(() -> run(job)).isInstanceOf(ProcessingJobOwnershipLostException.class);
        s.jdbc().sql("UPDATE materials SET status='PROCESSING' WHERE id=?").param(material).update();
        s.jdbc().sql("""
                INSERT INTO material_versions(id,material_id,version_number,processing_status,created_at)
                VALUES (?,?,2,'UPLOADED',now())
                """).params(UUID.randomUUID(),material).update();
        assertThatThrownBy(() -> run(job)).isInstanceOf(IllegalStateException.class);
        assertThat(s.jdbc().sql("SELECT count(*) FROM materials WHERE active_version_id IS NOT NULL")
                .query(Integer.class).single()).isZero();
    }
}
