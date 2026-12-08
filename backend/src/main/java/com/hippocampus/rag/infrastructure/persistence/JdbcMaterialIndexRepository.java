package com.hippocampus.rag.infrastructure.persistence;

import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.hippocampus.rag.port.MaterialIndexRepository;
import com.hippocampus.rag.port.IndexGeneration;
import com.hippocampus.materials.domain.ClaimedProcessingJob;
import com.hippocampus.materials.domain.MaterialReadiness;
import com.hippocampus.materials.domain.ProcessingJobType;
import com.hippocampus.materials.port.MaterialReadinessRepository;
import com.hippocampus.rag.port.EmbeddingJobRepository;

/** Exact pgvector search and the generated lexical index are maintained by PostgreSQL on write. */
public final class JdbcMaterialIndexRepository implements MaterialIndexRepository {
    private final JdbcClient jdbc;
    private final MaterialReadinessRepository readiness;
    private final EmbeddingJobRepository generations;

    public JdbcMaterialIndexRepository(JdbcClient jdbc, MaterialReadinessRepository readiness,
            EmbeddingJobRepository generations) {
        this.jdbc = jdbc;
        this.readiness = readiness;
        this.generations = generations;
    }

    @Override
    public boolean verifyAndPublish(ClaimedProcessingJob job, String chunkingVersion) {
        ProcessingJobType stage = job.jobType();
        if (stage != ProcessingJobType.INDEX && stage != ProcessingJobType.ACTIVATE) {
            throw new IllegalArgumentException("Expected an index transition");
        }
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("Index transitions require the job completion transaction");
        }
        if (jdbc.sql("""
                SELECT j.id FROM processing_jobs j JOIN material_versions mv ON j.material_version_id=mv.id
                JOIN materials m ON m.id=mv.material_id AND m.user_id=j.user_id
                WHERE j.id=? AND j.job_type=? AND j.material_version_id=? AND j.processing_version=?
                  AND j.status='RUNNING' AND j.locked_by=? AND j.attempt_count=? AND m.status<>'DELETED'
                FOR UPDATE OF j
                """).params(job.jobId(), stage.name(), job.materialVersionId(), job.processingVersion(),
                        job.workerId(), job.attemptNumber()).query(UUID.class).optional().isEmpty()) {
            return false;
        }
        // Share the creation lock with EMBED so concurrent initial activations converge on the same generation.
        var generation = generations.findPreferredGeneration().orElseThrow();
        if (generation.status() == IndexGeneration.Status.BUILDING) {
            jdbc.sql("SELECT pg_advisory_xact_lock(hashtext('hippocampus-initial-index-generation'))")
                    .query((r,n) -> true).single();
            generation = generations.findPreferredGeneration().orElseThrow();
        }
        var locked = readiness.lockAndRead(job.jobId());
        if (locked.isEmpty()) return false;
        var snapshot = locked.orElseThrow();
        var facts = snapshot.facts();
        if (!snapshot.latestVersion() || !facts.requiredStagesCompleted() || facts.requiredStageFailed()
                || facts.index() == MaterialReadiness.IndexPrerequisite.FAILED || !facts.provenanceValid() || !facts.usableEvidence()) {
            throw new IllegalStateException("Material is ineligible for indexing");
        }
        boolean activate = stage == ProcessingJobType.ACTIVATE;
        int completed = jdbc.sql("""
                SELECT count(DISTINCT prior.job_type) FROM processing_jobs prior JOIN processing_jobs current ON current.id=?
                WHERE prior.material_version_id=current.material_version_id AND prior.user_id=current.user_id
                  AND prior.processing_version=current.processing_version AND prior.status='COMPLETED'
                  AND (prior.job_type='EMBED' OR (? AND prior.job_type='INDEX'))
                """).params(job.jobId(), activate).query(Integer.class).single();
        if (completed != (activate ? 2 : 1)) throw new IllegalStateException("Incomplete indexing prerequisites");

        UUID version = job.materialVersionId();
        UUID id = generation.id();
        boolean initial = generation.status() == IndexGeneration.Status.BUILDING;
        String generationLock = initial ? " FOR UPDATE" : " FOR SHARE";
        if (jdbc.sql("""
                SELECT id FROM index_generations WHERE id=? AND status=? AND chunking_version=?
                    AND (status='BUILDING' OR activated_at IS NOT NULL)
                """ + generationLock).params(id, generation.status().name(), chunkingVersion).query(UUID.class).optional().isEmpty()
                || !hasRetrievableEmbeddings(version, id, generation.model().dimension())
                || !referencesMatchSource(version)) {
            throw new IllegalStateException("Incomplete or incompatible retrieval index");
        }
        if (!activate) {
            if (jdbc.sql("""
                    UPDATE material_versions SET indexed_generation_id=?, indexed_processing_version=?
                    WHERE id=? AND (indexed_generation_id IS NULL OR indexed_generation_id=?)
                    """).params(id, job.processingVersion(), version, id).update() != 1) {
                throw new IllegalStateException("A different generation already indexed this material version");
            }
            return true;
        }
        if (jdbc.sql("""
                UPDATE material_versions SET activated_at=COALESCE(activated_at,CURRENT_TIMESTAMP)
                WHERE id=? AND indexed_generation_id=?
                """).params(version, id).update() != 1) {
            throw new IllegalStateException("The indexed generation has changed");
        }
        if (initial) {
            jdbc.sql("UPDATE index_generations SET status='ACTIVE', activated_at=CURRENT_TIMESTAMP WHERE id=?")
                    .param(id).update();
        }
        jdbc.sql("UPDATE materials SET active_version_id=?, updated_at=CURRENT_TIMESTAMP WHERE id=?")
                .params(version, snapshot.materialId()).update();
        return true;
    }

    private boolean referencesMatchSource(UUID version) {
        // Fresh uploads can have no materialized citations yet. Existing citations must still match their targets.
        return jdbc.sql("""
                SELECT NOT EXISTS (
                    SELECT 1 FROM source_references r
                    JOIN material_versions mv ON mv.id=r.material_version_id
                    LEFT JOIN chunks c ON c.id=r.chunk_id AND c.material_version_id=mv.id
                    LEFT JOIN visual_assets v ON v.id=r.visual_asset_id AND v.material_version_id=mv.id
                    WHERE mv.id=? AND (r.material_id<>mv.material_id OR r.page_number>mv.page_count
                      OR (r.chunk_id IS NOT NULL AND (c.id IS NULL OR NOT c.is_active
                          OR r.document_node_id IS DISTINCT FROM c.document_node_id
                          OR r.page_number IS DISTINCT FROM CASE WHEN c.page_start=c.page_end THEN c.page_start END))
                      OR (r.visual_asset_id IS NOT NULL AND (v.id IS NULL
                          OR r.document_node_id IS DISTINCT FROM v.document_node_id
                          OR r.page_number IS DISTINCT FROM v.page_number))))
                """).param(version).query(Boolean.class).single();
    }

    private boolean hasRetrievableEmbeddings(UUID version, UUID generation, int dimension) {
        return jdbc.sql("""
                WITH eligible AS MATERIALIZED (
                    SELECT id, content FROM chunks WHERE material_version_id=? AND is_active FOR SHARE
                ), vectors AS MATERIALIZED (
                    SELECT e.chunk_id FROM chunk_embeddings e JOIN eligible c ON c.id=e.chunk_id
                    WHERE e.index_generation_id=? AND vector_dims(e.embedding)=? AND vector_norm(e.embedding)>0
                    FOR SHARE OF e
                )
                SELECT count(*)>0 AND count(*)=count(v.chunk_id)
                       AND bool_and(btrim(c.content)<>'') AND bool_or(length(to_tsvector('simple',c.content))>0)
                FROM eligible c LEFT JOIN vectors v ON v.chunk_id=c.id
                """).params(version,generation,dimension).query(Boolean.class).single();
    }
}
