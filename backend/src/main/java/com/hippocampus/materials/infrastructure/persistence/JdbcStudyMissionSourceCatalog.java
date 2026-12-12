package com.hippocampus.materials.infrastructure.persistence;

import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.learning.domain.SourceReadiness;
import com.hippocampus.learning.port.StudyMissionSourceCatalog;

public class JdbcStudyMissionSourceCatalog implements StudyMissionSourceCatalog {

    private static final String RESOLVE_SOURCE = """
            SELECT m.id AS material_id,
                   mv.id AS material_version_id,
                   CASE
                       WHEN m.status = 'READY' AND mv.processing_status = 'READY' THEN 'READY'
                       ELSE 'LIMITED'
                   END AS source_readiness,
                   EXISTS (
                       SELECT 1
                       FROM chunks c
                       WHERE c.material_version_id = mv.id
                         AND c.is_active = true
                         AND btrim(c.content) <> ''
                         AND (CAST(:documentNodeId AS UUID) IS NULL
                              OR c.document_node_id = CAST(:documentNodeId AS UUID))
                   ) AS grounded_text_available,
                   (SELECT CASE WHEN bool_or(EXISTS (SELECT 1 FROM current_figure_approvals a
                                         JOIN chunks reviewed ON reviewed.id=a.chunk_id
                                         WHERE a.visual_id=va.id AND a.owner_id=m.user_id
                                           AND (CAST(:documentNodeId AS UUID) IS NULL
                                                OR reviewed.document_node_id=CAST(:documentNodeId AS UUID)))) THEN 'SUPPORTED'
                                WHEN bool_or(va.interpretation_status = 'LIMITED') THEN 'LIMITED'
                                WHEN bool_or(va.interpretation_status IN ('UNASSESSED','SUPPORTED')) THEN 'UNASSESSED'
                                ELSE 'UNAVAILABLE' END
                    FROM visual_assets va
                    WHERE va.material_version_id = mv.id AND (CAST(:documentNodeId AS UUID) IS NULL
                        OR va.document_node_id = CAST(:documentNodeId AS UUID))) AS visual_capability
            FROM materials m
            JOIN material_versions mv
              ON mv.id = m.active_version_id
             AND mv.material_id = m.id
            WHERE m.id = :materialId
              AND m.user_id = :ownerId
              AND m.status IN ('READY', 'PARTIALLY_READY')
              AND mv.processing_status IN ('READY', 'PARTIALLY_READY')
              AND EXISTS (
                  SELECT 1
                  FROM material_topic_links link
                  WHERE link.topic_id = :topicId
                    AND link.material_id = m.id
                    AND link.status = 'ACTIVE'
                    AND (link.material_version_id IS NULL OR link.material_version_id = mv.id)
                    AND (link.document_node_id IS NULL
                         OR link.document_node_id = CAST(:documentNodeId AS UUID))
              )
              AND (CAST(:documentNodeId AS UUID) IS NULL OR EXISTS (
                  SELECT 1
                  FROM document_nodes node
                  WHERE node.id = CAST(:documentNodeId AS UUID)
                    AND node.material_version_id = mv.id
              ))
              AND EXISTS (
                  SELECT 1
                  FROM chunks c
                  WHERE c.material_version_id = mv.id
                    AND c.is_active = true
                    AND btrim(c.content) <> ''
                    AND (CAST(:documentNodeId AS UUID) IS NULL
                         OR c.document_node_id = CAST(:documentNodeId AS UUID))
              )
            """;

    private static final String TOPIC_SELECTIONS = """
            SELECT DISTINCT m.id AS material_id, link.document_node_id
            FROM material_topic_links link
            JOIN topics t ON t.id = link.topic_id AND t.status = 'ACTIVE'
            JOIN subjects s ON s.id = t.subject_id AND s.user_id = :ownerId AND s.status = 'ACTIVE'
            JOIN materials m ON m.id = link.material_id AND m.user_id = :ownerId
            WHERE link.topic_id = :topicId AND link.status = 'ACTIVE'
                AND (link.material_version_id IS NULL OR link.material_version_id = m.active_version_id)
                AND (link.document_node_id IS NULL OR NOT EXISTS (
                    SELECT 1 FROM material_topic_links whole
                    WHERE whole.topic_id = t.id AND whole.material_id = m.id AND whole.status = 'ACTIVE'
                        AND whole.document_node_id IS NULL
                        AND (whole.material_version_id IS NULL OR whole.material_version_id = m.active_version_id)
                ))
            ORDER BY material_id, document_node_id
            """;

    private final JdbcClient jdbcClient;

    public JdbcStudyMissionSourceCatalog(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    @Override
    public Optional<Resolution> resolve(
            UUID ownerId,
            UUID topicId,
            List<SourceSelection> selections) {
        List<ResolvedSource> resolved = new ArrayList<>(selections.size());
        for (SourceSelection selection : selections) {
            Optional<ResolvedSource> source = resolveSource(ownerId, topicId, selection);
            if (source.isEmpty()) {
                return Optional.empty();
            }
            resolved.add(source.get());
        }
        return Optional.of(new Resolution(resolved));
    }

    @Override
    public Resolution resolveForTopic(UUID ownerId, UUID topicId) {
        List<SourceSelection> selections = jdbcClient.sql(TOPIC_SELECTIONS)
                .param("ownerId", ownerId).param("topicId", topicId)
                .query((row, index) -> new SourceSelection(
                        row.getObject("material_id", UUID.class), row.getObject("document_node_id", UUID.class)))
                .list();
        return new Resolution(selections.stream().flatMap(selection -> resolveSource(ownerId, topicId, selection).stream())
                .toList());
    }

    private Optional<ResolvedSource> resolveSource(UUID ownerId, UUID topicId, SourceSelection selection) {
        return jdbcClient.sql(RESOLVE_SOURCE)
                .param("ownerId", ownerId)
                .param("topicId", topicId)
                .param("materialId", selection.materialId())
                .param("documentNodeId", selection.documentNodeId(), Types.OTHER)
                .query((result, rowNumber) -> new ResolvedSource(
                        result.getObject("material_id", UUID.class),
                        result.getObject("material_version_id", UUID.class),
                        selection.documentNodeId(),
                        SourceReadiness.valueOf(result.getString("source_readiness")),
                        result.getBoolean("grounded_text_available"),
                        VisualCapability.valueOf(result.getString("visual_capability"))))
                .optional();
    }
}
