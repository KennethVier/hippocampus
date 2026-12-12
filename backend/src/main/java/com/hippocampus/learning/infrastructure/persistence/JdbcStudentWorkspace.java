package com.hippocampus.learning.infrastructure.persistence;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import com.hippocampus.learning.port.StudentWorkspace;

public record JdbcStudentWorkspace(JdbcClient jdbc) implements StudentWorkspace {
    private static final String ACTIVE = """
            FROM topics t JOIN subjects s ON s.id=t.subject_id
            WHERE s.user_id=:owner AND s.status='ACTIVE' AND t.status='ACTIVE'
            AND (CAST(:topic AS uuid) IS NULL OR t.id=:topic)
            """;

    public List<Topic> topics(UUID owner, UUID topic) {
        return jdbc.sql("""
                SELECT t.id, t.name, t.description, s.id AS subject_id, s.name AS subject_name,
                    (SELECT max(a.completed_at) FROM study_missions m JOIN learning_activities a
                     ON a.study_mission_id=m.id WHERE m.topic_id=t.id AND m.user_id=:owner) AS studied_at
                """ + ACTIVE + " ORDER BY studied_at DESC NULLS LAST, t.updated_at DESC, t.id LIMIT 6")
                .param("owner", owner).param("topic", topic, java.sql.Types.OTHER)
                .query((rs, index) -> {
                    var studied = rs.getObject("studied_at", OffsetDateTime.class);
                    return new Topic(rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("description"),
                            rs.getObject("subject_id", UUID.class), rs.getString("subject_name"),
                            studied == null ? null : studied.toInstant());
                }).list();
    }

    public List<Mission> current(UUID owner, UUID topic) {
        return jdbc.sql("""
                SELECT m.id, t.id AS topic_id, t.name, m.status, m.review_record_id IS NOT NULL AS review
                FROM study_missions m JOIN topics t ON t.id=m.topic_id
                JOIN subjects s ON s.id=t.subject_id AND s.user_id=m.user_id
                WHERE m.user_id=:owner AND s.status='ACTIVE' AND t.status='ACTIVE'
                  AND m.status IN ('ACTIVE','PAUSED')
                  AND (CAST(:topic AS uuid) IS NULL OR t.id=:topic)
                ORDER BY m.updated_at DESC, m.id LIMIT 6
                """).param("owner", owner).param("topic", topic, java.sql.Types.OTHER).query(Mission.class).list();
    }

    public boolean lockTopic(UUID owner, UUID topic) {
        return jdbc.sql("SELECT t.id " + ACTIVE + " FOR UPDATE OF t")
                .param("owner", owner).param("topic", topic).query(UUID.class).optional().isPresent();
    }

    public java.util.Optional<UUID> completedTopic(UUID owner, UUID mission) {
        return jdbc.sql("SELECT topic_id FROM study_missions WHERE id=? AND user_id=? AND status='COMPLETED'")
                .params(mission, owner).query(UUID.class).optional();
    }

    public List<Practice> practice(UUID owner, UUID mission) {
        return jdbc.sql("""
                SELECT o.objective_text AS objective, COALESCE(e.event_type,a.activity_type) AS activity, e.outcome
                FROM study_missions m JOIN learning_activities a ON a.study_mission_id=m.id
                JOIN learning_objectives o ON o.id=a.learning_objective_id AND o.study_mission_id=m.id
                LEFT JOIN evidence_events e ON e.learning_activity_id=a.id AND e.user_id=m.user_id AND e.topic_id=m.topic_id
                WHERE m.user_id=? AND m.id=? AND m.status='COMPLETED' AND a.completed_at IS NOT NULL
                ORDER BY a.completed_at,a.id,e.occurred_at
                """).params(owner, mission).query(Practice.class).list();
    }

    public List<Opportunity> opportunities(UUID owner, UUID topic, boolean pendingOnly) {
        return jdbc.sql("""
                SELECT t.name AS topic_name,r.reason_code AS reason,r.eligible_at
                FROM review_records r JOIN topics t ON r.topic_id=t.id AND t.status='ACTIVE'
                JOIN subjects s ON s.id=t.subject_id AND s.user_id=r.user_id AND s.status='ACTIVE'
                WHERE r.user_id=:owner AND (CAST(:topic AS uuid) IS NULL OR r.topic_id=:topic)
                    AND (r.status='PENDING' OR (NOT :pendingOnly AND r.status='AVAILABLE'))
                    AND r.completed_at IS NULL
                ORDER BY r.eligible_at,r.id LIMIT 5
                """).param("owner", owner).param("topic", topic, java.sql.Types.OTHER)
                .param("pendingOnly", pendingOnly)
                .query((rs, index) -> new Opportunity(rs.getString("topic_name"),rs.getString("reason"),
                        rs.getObject("eligible_at", OffsetDateTime.class).toInstant())).list();
    }
}
