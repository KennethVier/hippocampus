package com.hippocampus.rag.infrastructure.persistence;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.materials.domain.VisualInterpretationStatus;
import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.rag.domain.EvidenceSourceReference;
import com.hippocampus.rag.domain.RetrievalScope;
import com.hippocampus.rag.port.EvidenceImageRepository;
import com.hippocampus.rag.port.EvidenceVisualRepository;
import com.hippocampus.rag.port.EvidenceVisualSource;

public final class JdbcEvidenceVisualRepository implements EvidenceVisualRepository, EvidenceImageRepository {
    private static final String VISUAL_COLUMNS = """
            SELECT c.id AS selected_chunk_id, va.id AS visual_id, m.id AS material_id,
                   va.material_version_id, va.document_node_id, va.page_number, va.visual_type,
                   va.caption, va.nearby_text, %s AS interpretation_status, cvl.relationship_type
            """;
    private static final String SCOPED_VISUALS = """
            FROM chunk_visual_links cvl
            JOIN chunks c
              ON c.id = cvl.chunk_id
             AND c.material_version_id = cvl.material_version_id
            JOIN material_versions mv ON mv.id = c.material_version_id
            JOIN materials m ON m.id = mv.material_id
            JOIN visual_assets va
              ON va.id = cvl.visual_asset_id
             AND va.material_version_id = cvl.material_version_id
             AND va.material_version_id = c.material_version_id
            %s
            WHERE c.id IN (:selectedChunkIds)
              AND c.is_active = true
              AND m.user_id = :userId
              AND m.status <> 'DELETED'
              AND m.active_version_id = c.material_version_id
              AND c.material_version_id IN (:versionIds)
            """;
    private static final String APPROVAL = """
            JOIN current_figure_approvals approval ON approval.visual_id=va.id
                AND approval.chunk_id=c.id AND approval.target=:target
            """;
    private static final String ORDER = """
            ORDER BY c.id ASC, va.page_number ASC, va.id ASC, cvl.relationship_type ASC
            """;

    private final JdbcClient jdbc;

    public JdbcEvidenceVisualRepository(JdbcClient jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public List<EvidenceVisualSource> findLinkedVisuals(
            RetrievalScope scope, Set<UUID> selectedChunkIds) {
        return linkedVisuals(scope, selectedChunkIds, null);
    }

    @Override
    public List<EvidenceVisualSource> findApprovedVisuals(RetrievalScope scope, Set<UUID> selectedChunkIds, String target) {
        return linkedVisuals(scope, selectedChunkIds, Objects.requireNonNull(target));
    }

    private List<EvidenceVisualSource> linkedVisuals(RetrievalScope scope, Set<UUID> selectedChunkIds, String target) {
        Objects.requireNonNull(scope, "scope must not be null");
        Objects.requireNonNull(selectedChunkIds, "selectedChunkIds must not be null");
        if (scope.isEmpty() || selectedChunkIds.isEmpty()) {
            return List.of();
        }
        String status = target == null ? "va.interpretation_status" : "'SUPPORTED'";
        return scopedVisuals(VISUAL_COLUMNS.formatted(status), ORDER, scope, selectedChunkIds, target)
                .query((row, rowNumber) -> new EvidenceVisualSource(
                        row.getObject("selected_chunk_id", UUID.class),
                        row.getObject("visual_id", UUID.class),
                        row.getObject("material_id", UUID.class),
                        row.getObject("material_version_id", UUID.class),
                        row.getObject("document_node_id", UUID.class),
                        row.getInt("page_number"),
                        row.getString("visual_type"),
                        row.getString("caption"),
                        row.getString("nearby_text"),
                        row.getString("interpretation_status"),
                        row.getString("relationship_type")))
                .list();
    }

    @Override
    public List<LinkedImage> findLinkedImage(
            RetrievalScope scope, EvidenceSourceReference visual, Set<UUID> selectedChunkIds) {
        return linkedImage(scope, visual, selectedChunkIds, null);
    }

    @Override
    public List<LinkedImage> findApprovedImage(RetrievalScope scope, EvidenceSourceReference visual,
            Set<UUID> selectedChunkIds, String target) {
        return linkedImage(scope, visual, selectedChunkIds, Objects.requireNonNull(target));
    }

    private List<LinkedImage> linkedImage(RetrievalScope scope, EvidenceSourceReference visual,
            Set<UUID> selectedChunkIds, String target) {
        if (scope.isEmpty() || selectedChunkIds.isEmpty()) {
            return List.of();
        }
        String status = target == null ? "va.interpretation_status" : "'SUPPORTED'";
        return scopedVisuals("""
                SELECT DISTINCT c.id, va.storage_key, va.content_hash, %s AS interpretation_status, %s AS approval_id, c.content
                """.formatted(status, target == null ? "NULL::uuid" : "approval.id"), """
                AND va.id = :visualId
                AND m.id = :materialId
                AND va.material_version_id = :versionId
                AND va.document_node_id IS NOT DISTINCT FROM :nodeId
                AND va.page_number = :pageNumber
                """ + (target == null ? " AND va.interpretation_status IN ('SUPPORTED', 'LIMITED')" : ""),
                scope, selectedChunkIds, target)
                .param("visualId", visual.visualId())
                .param("materialId", visual.materialId())
                .param("versionId", visual.materialVersionId())
                .param("nodeId", visual.documentNodeId())
                .param("pageNumber", visual.pageNumber())
                .query((row, rowNumber) -> new LinkedImage(
                        row.getObject("id", UUID.class),
                        new BinaryObjectKey(row.getString("storage_key")),
                        row.getString("content_hash"),
                        VisualInterpretationStatus.valueOf(row.getString("interpretation_status")),
                        row.getObject("approval_id", UUID.class), target == null ? null : row.getString("content")))
                .list();
    }

    private JdbcClient.StatementSpec scopedVisuals(
            String columns, String constraints, RetrievalScope scope, Set<UUID> selectedChunkIds, String target) {
        boolean hasWholeVersions = !scope.wholeMaterialVersionIds().isEmpty();
        boolean hasNodes = !scope.allowedDocumentNodeIds().isEmpty();
        String sql = columns + SCOPED_VISUALS.formatted(target == null ? "" : APPROVAL)
                + authorizationClause("c", hasWholeVersions, hasNodes)
                + authorizationClause("va", hasWholeVersions, hasNodes)
                + constraints;
        JdbcClient.StatementSpec statement = jdbc.sql(sql)
                .param("selectedChunkIds", selectedChunkIds)
                .param("userId", scope.userId())
                .param("versionIds", scope.allowedMaterialVersionIds());
        if (target != null) statement = statement.param("target", target);
        if (hasWholeVersions) {
            statement = statement.param("wholeVersionIds", scope.wholeMaterialVersionIds());
        }
        if (hasNodes) {
            statement = statement.param("nodeIds", scope.allowedDocumentNodeIds());
        }
        return statement;
    }

    private static String authorizationClause(String alias, boolean hasWholeVersions, boolean hasNodes) {
        if (hasWholeVersions && hasNodes) {
            return "  AND (" + alias + ".material_version_id IN (:wholeVersionIds)"
                    + " OR " + alias + ".document_node_id IN (:nodeIds))\n";
        }
        if (hasWholeVersions) {
            return "  AND " + alias + ".material_version_id IN (:wholeVersionIds)\n";
        }
        return "  AND " + alias + ".document_node_id IN (:nodeIds)\n";
    }
}
