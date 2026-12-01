package com.hippocampus.progress.infrastructure.persistence;

import java.util.ArrayList;
import java.util.UUID;

import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.hippocampus.progress.domain.EvidenceEvent;
import com.hippocampus.progress.domain.LearningEvidence;
import com.hippocampus.progress.port.ReviewEvidenceHistory;

@Repository
@Lazy
public class JdbcReviewEvidenceHistory implements ReviewEvidenceHistory {
    // A single statement sees the event and projection from the same committed attempt transaction.
    private static final String SNAPSHOT = """
            WITH owned_topics AS (
                SELECT t.id FROM topics t JOIN subjects s ON s.id = t.subject_id
                WHERE s.user_id = :ownerId AND s.status = 'ACTIVE' AND t.status = 'ACTIVE'
            )
            SELECT p.id, p.user_id, p.topic_id, p.subtopic_id, p.concept_key,
                   p.evidence_dimension, p.state, p.supporting_event_count, p.last_observed_at, p.updated_at,
                   NULL AS student_attempt_id, NULL AS learning_activity_id, NULL AS event_type,
                   NULL AS outcome, NULL AS difficulty, NULL AS confidence, NULL AS occurred_at, NULL AS created_at
            FROM learning_evidence p
            JOIN owned_topics t ON t.id = p.topic_id
            LEFT JOIN subtopics st ON st.id = p.subtopic_id AND st.topic_id = t.id
            WHERE p.user_id = :ownerId AND (p.subtopic_id IS NULL OR st.status = 'ACTIVE')
            UNION ALL
            SELECT e.id, e.user_id, e.topic_id, e.subtopic_id, e.concept_key,
                   NULL, NULL, NULL, NULL, NULL,
                   e.student_attempt_id, e.learning_activity_id, e.event_type, e.outcome,
                   e.difficulty, e.confidence, e.occurred_at, e.created_at
            FROM evidence_events e
            JOIN owned_topics t ON t.id = e.topic_id
            JOIN student_attempts a ON a.id = e.student_attempt_id
                AND a.user_id = e.user_id AND a.learning_activity_id = e.learning_activity_id
            JOIN learning_activities activity ON activity.id = a.learning_activity_id
            JOIN study_missions mission ON mission.id = activity.study_mission_id
                AND mission.user_id = e.user_id AND mission.topic_id = e.topic_id
                AND mission.subtopic_id IS NOT DISTINCT FROM e.subtopic_id
            JOIN learning_objectives objective ON objective.id = activity.learning_objective_id
                AND objective.study_mission_id = mission.id
                AND (e.concept_key IS NOT DISTINCT FROM objective.concept_key
                    OR (mission.review_record_id IS NULL AND e.concept_key = objective.objective_text
                        AND (objective.concept_key IS NULL OR objective.concept_key ~ '^[[:space:]]*$')))
            LEFT JOIN subtopics st ON st.id = e.subtopic_id AND st.topic_id = t.id
            WHERE e.user_id = :ownerId AND (e.subtopic_id IS NULL OR st.status = 'ACTIVE')
            """;

    private final JdbcClient jdbc;

    public JdbcReviewEvidenceHistory(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Snapshot findOwnedSnapshot(UUID ownerId) {
        return jdbc.sql(SNAPSHOT).param("ownerId", ownerId).query(rows -> {
            var projections = new ArrayList<LearningEvidence>();
            var events = new ArrayList<EvidenceEvent>();
            while (rows.next()) {
                if (rows.getString("event_type") == null) {
                    projections.add(JdbcLearningEvidenceRepository.mapEvidence(rows, 0));
                } else {
                    events.add(JdbcEvidenceEventRepository.mapEvent(rows, 0));
                }
            }
            return new Snapshot(projections, events);
        });
    }
}
