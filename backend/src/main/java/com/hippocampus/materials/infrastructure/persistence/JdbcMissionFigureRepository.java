package com.hippocampus.materials.infrastructure.persistence;

import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.learning.port.MissionFigureRepository;
import com.hippocampus.materials.port.ReadVerifiedFigure;
import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.materials.port.BinaryObjectStore;

public final class JdbcMissionFigureRepository implements MissionFigureRepository {
    private final JdbcClient jdbc;
    private final BinaryObjectStore storage;

    public JdbcMissionFigureRepository(JdbcClient jdbc, BinaryObjectStore storage) {
        this.jdbc = jdbc;
        this.storage = storage;
    }

    private Optional<Row> resolve(UUID owner, UUID mission, UUID activity, boolean lock) {
        String share = lock ? " FOR SHARE" : "";
        return jdbc.sql("""
                SELECT sr.id, m.title, v.page_number, v.caption, v.storage_key, v.content_hash
                FROM study_missions sm
                JOIN topics t ON t.id = sm.topic_id AND t.status = 'ACTIVE'
                JOIN subjects s ON s.id = t.subject_id AND s.user_id = sm.user_id AND s.status = 'ACTIVE'
                JOIN learning_activities a ON a.id = sm.current_activity_id AND a.study_mission_id = sm.id
                JOIN generated_artifacts g ON g.id = a.generated_artifact_id AND g.user_id = sm.user_id
                JOIN learning_objectives obj ON obj.id = a.learning_objective_id AND obj.study_mission_id = sm.id
                    AND obj.visual_identification_required AND starts_with(obj.concept_key, 'visual:')
                    AND obj.display_name = g.content_payload->>'concept'
                JOIN activity_source_references ar ON ar.learning_activity_id = a.id
                JOIN generated_artifact_sources gs ON gs.generated_artifact_id = g.id
                    AND gs.source_reference_id = ar.source_reference_id
                JOIN source_references sr ON sr.id = ar.source_reference_id
                    AND sr.id::text = g.content_payload->>'sourceReferenceId'
                JOIN materials m ON m.id = sr.material_id AND m.user_id = sm.user_id
                    AND m.active_version_id = sr.material_version_id AND m.status IN ('READY','PARTIALLY_READY')
                JOIN material_versions mv ON mv.id = m.active_version_id AND mv.material_id = m.id
                    AND mv.processing_status IN ('READY','PARTIALLY_READY')
                JOIN visual_assets v ON v.id = sr.visual_asset_id AND v.id::text = g.content_payload->>'visualId'
                    AND v.material_version_id = mv.id
                    AND v.document_node_id IS NOT DISTINCT FROM sr.document_node_id AND v.page_number = sr.page_number
                JOIN current_figure_approvals approval ON approval.visual_id = v.id
                    AND approval.id::text = g.content_payload->>'figureApprovalId'
                    AND approval.target = obj.display_name AND approval.owner_id = sm.user_id
                WHERE sm.user_id = :owner AND sm.id = :mission AND a.id = :activity
                    AND a.activity_type = 'VISUAL' AND a.represented_action_type = 'RETRIEVE'
                    AND (g.prompt_id, g.prompt_version) IN (('VISUAL_IDENTIFICATION_V1','1'), ('VISUAL_IDENTIFICATION_V2','2'))
                    AND g.validation_status = 'VALIDATED' AND g.task_type = 'QUESTION_GENERATION'
                    AND g.artifact_type = 'QUESTION' AND g.grounding_mode = sm.grounding_mode
                    AND jsonb_array_length(g.content_payload->'sourceReferences') > 0
                    AND NOT EXISTS (
                        SELECT 1 FROM jsonb_array_elements_text(g.content_payload->'sourceReferences') cited(id)
                        WHERE NOT EXISTS (
                            SELECT 1 FROM chunks c
                            JOIN chunk_visual_links cv ON cv.chunk_id = c.id AND cv.material_version_id = mv.id
                                AND cv.visual_asset_id = v.id
                            JOIN source_references cr ON cr.chunk_id = c.id AND cr.material_id = m.id
                                AND cr.material_version_id = mv.id AND cr.document_node_id IS NOT DISTINCT FROM c.document_node_id
                            JOIN activity_source_references acr ON acr.source_reference_id = cr.id AND acr.learning_activity_id = a.id
                            JOIN generated_artifact_sources gcr ON gcr.source_reference_id = cr.id AND gcr.generated_artifact_id = g.id
                            WHERE c.id = approval.chunk_id AND c.id::text = cited.id AND c.material_version_id = mv.id AND c.is_active
                                AND EXISTS (SELECT 1 FROM mission_materials mm WHERE mm.study_mission_id = sm.id
                                    AND mm.material_version_id = mv.id AND mm.material_id = m.id
                                    AND (mm.document_node_id IS NULL OR mm.document_node_id = v.document_node_id)%s)
                                AND EXISTS (SELECT 1 FROM mission_materials mm WHERE mm.study_mission_id = sm.id
                                    AND mm.material_version_id = mv.id AND mm.material_id = m.id
                                    AND (mm.document_node_id IS NULL OR mm.document_node_id = c.document_node_id)%s)
                                AND EXISTS (SELECT 1 FROM material_topic_links l WHERE l.material_id = m.id
                                    AND l.topic_id = t.id AND l.status = 'ACTIVE'
                                    AND (l.material_version_id IS NULL OR l.material_version_id = mv.id)
                                    AND (l.document_node_id IS NULL OR l.document_node_id = v.document_node_id)%s)
                                AND EXISTS (SELECT 1 FROM material_topic_links l WHERE l.material_id = m.id
                                    AND l.topic_id = t.id AND l.status = 'ACTIVE'
                                    AND (l.material_version_id IS NULL OR l.material_version_id = mv.id)
                                    AND (l.document_node_id IS NULL OR l.document_node_id = c.document_node_id)%s)
                            %s
                        ))
                %s
                """.formatted(share, share, share, share, share, share)).param("owner", owner).param("mission", mission).param("activity", activity)
                .query((r, i) -> new Row(new Figure(r.getObject("id", UUID.class), r.getString("title"),
                        r.getInt("page_number"), r.getString("caption")), new BinaryObjectKey(r.getString("storage_key")),
                        r.getString("content_hash"))).optional();
    }

    @Override
    public Optional<Figure> findVerified(UUID owner, UUID mission, UUID activity) {
        return resolve(owner, mission, activity, false)
                .filter(row -> verifiedImage(row).isPresent()).map(Row::figure);
    }

    @Override
    public boolean lockAuthorized(UUID owner, UUID mission, UUID activity) {
        return resolve(owner, mission, activity, true).isPresent();
    }

    @Override
    public Optional<Image> read(UUID owner, UUID mission, UUID activity, UUID reference) {
        return resolve(owner, mission, activity, false).filter(row -> row.figure().sourceReferenceId().equals(reference))
                .flatMap(this::verifiedImage);
    }

    private Optional<Image> verifiedImage(Row row) {
        try {
            var binary = ReadVerifiedFigure.read(storage, row.key(), row.hash());
            return Optional.of(new Image(binary.mediaType(), binary.bytes()));
        } catch (IllegalArgumentException unavailable) {
            return Optional.empty();
        }
    }

    private record Row(Figure figure, BinaryObjectKey key, String hash) {}
}
