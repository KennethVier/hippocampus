package com.hippocampus.materials.infrastructure.persistence;

import java.sql.Types;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.materials.port.SourceBrowser;

public record JdbcSourceBrowser(JdbcClient jdbc) implements SourceBrowser {
    private static final String ACTIVE = """
            FROM materials m JOIN material_versions v ON v.id=m.active_version_id AND v.material_id=m.id
            WHERE m.id=:material AND m.user_id=:owner AND v.id=:version
              AND m.status IN ('READY','PARTIALLY_READY') AND v.processing_status IN ('READY','PARTIALLY_READY')
            """;
    private static final String SUPPORTED = """
            m.mime_type IN ('application/pdf','image/png','image/jpeg','text/plain') AND v.storage_key IS NOT NULL
            """;
    private static final String TEXT = """
            EXISTS (SELECT 1 FROM chunks c WHERE c.material_version_id=v.id AND c.is_active
                    AND btrim(c.content)<>'')
            """;

    public Optional<Version> version(UUID owner, UUID material, UUID version) {
        return jdbc.sql("SELECT v.id,v.version_number AS number,CASE WHEN " + SUPPORTED + " THEN m.mime_type END AS media_type," + TEXT + """
                 AS text, EXISTS (SELECT 1 FROM visual_assets a JOIN current_figure_approvals f
                 ON f.visual_id=a.id WHERE f.owner_id=m.user_id AND a.material_version_id=v.id) AS figures
                """ + ACTIVE).param("owner", owner).param("material", material).param("version", version)
                .query(Version.class).optional();
    }

    public Optional<Original> original(UUID owner, UUID material, UUID version) {
        return jdbc.sql("SELECT v.storage_key, m.mime_type " + ACTIVE + " AND " + SUPPORTED)
                .param("owner", owner).param("material", material).param("version", version)
                .query((rs, index) -> new Original(new BinaryObjectKey(rs.getString(1)), rs.getString(2))).optional();
    }

    public List<UUID> selectable(UUID owner, UUID material, UUID version) {
        return jdbc.sql("""
                SELECT DISTINCT n.id
                FROM document_nodes n JOIN chunks c ON c.document_node_id=n.id
                    AND c.material_version_id=n.material_version_id AND c.is_active AND btrim(c.content)<>''
                WHERE n.material_version_id=:version AND EXISTS (SELECT 1
                """ + ACTIVE + ")").param("owner", owner).param("version", version).param("material", material)
                .query(UUID.class).list();
    }

    public boolean canOpenCitation(UUID owner, UUID mission, UUID activity, UUID reference) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1 FROM study_missions sm
                    JOIN topics t ON t.id=sm.topic_id AND t.status='ACTIVE'
                    JOIN subjects s ON s.id=t.subject_id AND s.user_id=sm.user_id AND s.status='ACTIVE'
                    JOIN learning_activities a ON a.study_mission_id=sm.id AND a.id=sm.current_activity_id
                    JOIN activity_source_references ar ON ar.learning_activity_id=a.id
                    JOIN source_references sr ON sr.id=ar.source_reference_id
                    JOIN mission_materials mm ON mm.study_mission_id=sm.id AND mm.material_id=sr.material_id
                        AND mm.material_version_id=sr.material_version_id
                        AND (mm.document_node_id IS NULL OR mm.document_node_id=sr.document_node_id)
                    JOIN material_topic_links l ON l.topic_id=t.id AND l.material_id=sr.material_id
                        AND l.status='ACTIVE' AND (l.material_version_id IS NULL OR l.material_version_id=sr.material_version_id)
                        AND (l.document_node_id IS NULL OR l.document_node_id=sr.document_node_id)
                    WHERE sm.user_id=? AND sm.id=? AND a.id=? AND sr.id=?
                        AND (a.activity_type<>'VISUAL' OR a.status='COMPLETED')
                )
                """).params(owner, mission, activity, reference).query(Boolean.class).single();
    }

    public List<Mapping> mappings(UUID owner, UUID topic) {
        return jdbc.sql("""
                SELECT DISTINCT ON (m.id,l.document_node_id) m.id AS material_id,v.id AS version_id,m.title,m.status,l.document_node_id,
                    COALESCE(n.title,n.node_type) AS section,
                    COALESCE(m.status IN ('READY','PARTIALLY_READY') AND v.processing_status IN ('READY','PARTIALLY_READY')
                    AND EXISTS (SELECT 1 FROM chunks c WHERE c.material_version_id=v.id AND c.is_active
                        AND btrim(c.content)<>'' AND (l.document_node_id IS NULL OR c.document_node_id=n.id)),false) AS available
                FROM material_topic_links l JOIN topics t ON t.id=l.topic_id AND t.status='ACTIVE'
                JOIN subjects s ON s.id=t.subject_id AND s.user_id=:owner AND s.status='ACTIVE'
                JOIN materials m ON m.id=l.material_id AND m.user_id=:owner AND m.status<>'DELETED'
                LEFT JOIN material_versions v ON v.id=m.active_version_id AND v.material_id=m.id
                LEFT JOIN document_nodes n ON n.id=l.document_node_id AND n.material_version_id=v.id
                WHERE t.id=:topic AND l.status='ACTIVE'
                    AND (l.material_version_id IS NULL OR l.material_version_id=v.id)
                    AND (l.document_node_id IS NULL OR n.id IS NOT NULL)
                ORDER BY m.id,l.document_node_id,l.created_at DESC,l.id
                """).param("owner", owner).param("topic", topic).query(Mapping.class).list();
    }

    public boolean associate(UUID owner, UUID topic, UUID material, UUID version, UUID node) {
        // Same USER_SELECTED link identity as the organization workflow, pinned to an active, usable scope.
        return jdbc.sql("""
                INSERT INTO material_topic_links (id,topic_id,material_id,material_version_id,document_node_id,
                    link_origin,status,created_at,updated_at)
                SELECT :id,:topic,m.id,v.id,:node,'USER_SELECTED','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP
                """ + ACTIVE + """
                AND EXISTS (SELECT 1 FROM topics t JOIN subjects s ON s.id=t.subject_id
                    WHERE t.id=:topic AND s.user_id=:owner AND s.status='ACTIVE' AND t.status='ACTIVE')
                AND (CAST(:node AS uuid) IS NULL OR EXISTS (SELECT 1 FROM document_nodes n
                    WHERE n.id=:node AND n.material_version_id=v.id))
                AND EXISTS (SELECT 1 FROM chunks c WHERE c.material_version_id=v.id AND c.is_active
                    AND btrim(c.content)<>'' AND (CAST(:node AS uuid) IS NULL OR c.document_node_id=:node))
                ON CONFLICT (topic_id,material_id,material_version_id,document_node_id) WHERE status='ACTIVE'
                    DO UPDATE SET status='ACTIVE'
                """).param("id", UUID.randomUUID()).param("topic", topic).param("material", material)
                .param("version", version).param("owner", owner).param("node", node, Types.OTHER).update() == 1;
    }
}
