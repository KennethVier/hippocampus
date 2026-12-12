package com.hippocampus.materials.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.materials.port.FigureApprovalRepository;

public final class JdbcFigureApprovalRepository implements FigureApprovalRepository {
    // No role or membership is provisioned by the application.
    private static final String OPERATOR =
            "pg_has_role(session_user, to_regrole('hippocampus_figure_operator'), 'MEMBER') IS TRUE";
    private static final String EXACT_SOURCE = """
            FROM figure_review_sources
            WHERE owner_id=:owner AND material_id=:material AND version_id=:version
                AND visual_id=:visual AND chunk_id=:chunk AND content_hash=:hash AND context_hash=:context
            AND
            """ + OPERATOR;

    private final JdbcClient jdbc;

    public JdbcFigureApprovalRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private JdbcClient.StatementSpec bind(String query, Review review) {
        return jdbc.sql(query).param("owner", review.ownerId()).param("material", review.materialId())
                .param("version", review.versionId()).param("visual", review.visualId())
                .param("chunk", review.chunkId()).param("hash", review.contentHash()).param("context", review.contextHash());
    }

    @Override
    public Optional<BinaryObjectKey> authorizedOriginal(Review review) {
        return bind("SELECT storage_key " + EXACT_SOURCE, review).query(String.class).optional().map(BinaryObjectKey::new);
    }

    @Override
    public UUID recordVerified(Review review) {
        return bind("""
                SELECT public.record_figure_approval(:owner,:material,:version,:visual,:chunk,:hash,:context,:target,:note)
                """, review).param("target", review.target()).param("note", review.observation()).query(UUID.class).optional()
                .orElseThrow(() -> new IllegalArgumentException("Figure review unavailable"));
    }

    @Override
    public void revoke(UUID ownerId, UUID approvalId) {
        jdbc.sql("SELECT public.revoke_figure_approval(:owner,:id)").param("id", approvalId).param("owner", ownerId)
                .query(UUID.class).optional().orElseThrow(() -> new IllegalArgumentException("Figure review unavailable"));
    }
}
