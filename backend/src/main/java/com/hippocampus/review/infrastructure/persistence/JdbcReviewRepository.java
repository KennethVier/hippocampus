package com.hippocampus.review.infrastructure.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.review.domain.ReviewPolicy.Decision;
import com.hippocampus.review.domain.ReviewPolicy.Priority;
import com.hippocampus.review.domain.ReviewPolicy.Reason;
import com.hippocampus.review.domain.ReviewPolicy.Status;
import com.hippocampus.review.domain.ReviewPolicy.Target;
import com.hippocampus.review.domain.ReviewRecord;
import com.hippocampus.review.port.ReviewRepository;

@Repository
@Lazy
public class JdbcReviewRepository implements ReviewRepository {
    private static final List<String> REASON_CODES = Arrays.stream(Reason.values()).map(Reason::name).toList();
    private static final String READ = """
            SELECT r.*, t.name AS topic_name, st.name AS subtopic_name, m.id AS mission_id,
                   basis.event_type AS supporting_event_type,
                   CASE WHEN basis.link_count = basis.valid_count AND basis.dimension_count = 1
                        THEN basis.event_ids ELSE ARRAY[]::text[] END AS supporting_ids
            FROM review_records r
            JOIN topics t ON t.id = r.topic_id AND t.status = 'ACTIVE'
            JOIN subjects s ON s.id = t.subject_id AND s.user_id = r.user_id AND s.status = 'ACTIVE'
            LEFT JOIN subtopics st ON st.id = r.subtopic_id AND st.topic_id = r.topic_id
            LEFT JOIN study_missions m ON m.review_record_id = r.id AND m.user_id = r.user_id
                AND m.topic_id = r.topic_id
            CROSS JOIN LATERAL (
                SELECT count(*) AS link_count, count(objective.id) AS valid_count,
                       count(DISTINCT e.event_type) AS dimension_count, min(e.event_type) AS event_type,
                       array_agg(l.evidence_event_id::text) AS event_ids
                FROM review_evidence_links l
                LEFT JOIN evidence_events e ON e.id = l.evidence_event_id
                    AND e.user_id = r.user_id AND e.topic_id = r.topic_id
                    AND e.subtopic_id IS NOT DISTINCT FROM r.subtopic_id
                    AND e.concept_key IS NOT DISTINCT FROM r.concept_key
                    AND e.event_type IN ('RETRIEVAL_ATTEMPT', 'UNDERSTANDING_ATTEMPT',
                                         'CONNECTION_ATTEMPT', 'APPLICATION_ATTEMPT', 'VISUAL_IDENTIFICATION')
                LEFT JOIN student_attempts a ON a.id = e.student_attempt_id
                    AND a.user_id = e.user_id AND a.learning_activity_id = e.learning_activity_id
                LEFT JOIN learning_activities activity ON activity.id = a.learning_activity_id
                LEFT JOIN study_missions mission ON mission.id = activity.study_mission_id
                    AND mission.user_id = e.user_id AND mission.topic_id = e.topic_id
                    AND mission.subtopic_id IS NOT DISTINCT FROM e.subtopic_id
                LEFT JOIN learning_objectives objective ON objective.id = activity.learning_objective_id
                    AND objective.study_mission_id = mission.id
                    AND (e.concept_key IS NOT DISTINCT FROM objective.concept_key
                        OR (mission.review_record_id IS NULL AND e.concept_key = objective.objective_text
                            AND (objective.concept_key IS NULL OR objective.concept_key ~ '^[[:space:]]*$')))
                WHERE l.review_record_id = r.id AND l.user_id = r.user_id AND l.topic_id = r.topic_id
            ) basis
            WHERE r.user_id = :ownerId AND (r.subtopic_id IS NULL OR st.status = 'ACTIVE')
                AND (r.concept_key IS NULL OR r.concept_key !~ '^[[:space:]]*$')
            """;

    private final JdbcClient jdbc;

    public JdbcReviewRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void lockQueue(UUID ownerId) {
        jdbc.sql("SELECT id FROM users WHERE id = :ownerId FOR NO KEY UPDATE")
                .param("ownerId", ownerId).query(UUID.class).single();
    }

    @Override
    public List<ReviewRecord> findDue(UUID ownerId, Instant now) {
        return jdbc.sql(READ + """
                AND r.status = 'AVAILABLE' AND r.completed_at IS NULL AND r.eligible_at <= :now
                AND m.id IS NULL AND r.reason_code IN (:reasons)
                AND basis.link_count = basis.valid_count AND basis.dimension_count = 1
                ORDER BY CASE r.priority WHEN 'HIGH' THEN 1 WHEN 'MEDIUM' THEN 2 ELSE 3 END,
                         r.eligible_at, r.id
                """).param("ownerId", ownerId).param("now", utc(now)).param("reasons", REASON_CODES)
                .query(JdbcReviewRepository::map).list();
    }

    @Override
    public List<ReviewRecord> findOwnedForRefresh(UUID ownerId) {
        return jdbc.sql(READ + " ORDER BY r.id FOR NO KEY UPDATE OF r")
                .param("ownerId", ownerId).query(JdbcReviewRepository::map).list();
    }

    @Override
    public Optional<ReviewRecord> findOwnedForStart(UUID ownerId, UUID reviewId) {
        return jdbc.sql(READ + " AND r.id = :reviewId FOR NO KEY UPDATE OF r")
                .param("ownerId", ownerId).param("reviewId", reviewId)
                .query(JdbcReviewRepository::map).optional();
    }

    @Override
    public List<ReviewRecord> findAwaitingPreparation(UUID ownerId) {
        return jdbc.sql(READ + """
                AND r.status = 'IN_PROGRESS' AND m.status IN ('ACTIVE', 'PAUSED')
                AND m.subtopic_id IS NOT DISTINCT FROM r.subtopic_id
                AND NOT EXISTS (SELECT 1 FROM learning_activities a WHERE a.study_mission_id = m.id)
                ORDER BY r.updated_at, r.id
                """).param("ownerId", ownerId).query(JdbcReviewRepository::map).list();
    }

    @Override
    public Optional<EvidenceEventType> findSupportingEventType(UUID ownerId, UUID reviewId, UUID missionId) {
        return jdbc.sql(READ + """
                AND r.id = :reviewId AND r.status = 'IN_PROGRESS' AND m.id = :missionId
                AND m.subtopic_id IS NOT DISTINCT FROM r.subtopic_id
                AND basis.link_count = basis.valid_count AND basis.dimension_count = 1
                """).param("ownerId", ownerId).param("reviewId", reviewId).param("missionId", missionId)
                .query((row, index) -> EvidenceEventType.valueOf(row.getString("supporting_event_type"))).optional();
    }

    @Override
    public void applyDecision(Decision decision, Instant now) {
        UUID id = decision.existingOpenReviewId().orElseGet(UUID::randomUUID);
        Target target = decision.target();
        Status status = decision.eligibleAt().isAfter(now) ? Status.PENDING : Status.AVAILABLE;
        String write = decision.existingOpenReviewId().isPresent() ? """
                UPDATE review_records
                SET priority = :priority, reason_code = :reason, eligible_at = :eligibleAt,
                    status = :status, updated_at = :now
                WHERE id = :id AND user_id = :ownerId AND topic_id = :topicId
                    AND subtopic_id IS NOT DISTINCT FROM :subtopicId
                    AND concept_key IS NOT DISTINCT FROM :conceptKey AND status IN ('PENDING', 'AVAILABLE')
                """ : """
                INSERT INTO review_records (id, user_id, topic_id, subtopic_id, concept_key,
                                            status, priority, reason_code, eligible_at, created_at, updated_at)
                SELECT :id, :ownerId, t.id, :subtopicId, :conceptKey,
                       :status, :priority, :reason, :eligibleAt, :now, :now
                FROM topics t JOIN subjects s ON s.id = t.subject_id
                WHERE t.id = :topicId AND s.user_id = :ownerId
                """;
        requireOne(jdbc.sql(write).param("id", id).param("ownerId", target.userId())
                .param("topicId", target.topicId()).param("subtopicId", target.subtopicId(), Types.OTHER)
                .param("conceptKey", target.conceptKey(), Types.VARCHAR).param("status", status.name())
                .param("priority", decision.priority().name()).param("reason", decision.reason().name())
                .param("eligibleAt", utc(decision.eligibleAt())).param("now", utc(now)).update());

        jdbc.sql("""
                DELETE FROM review_evidence_links
                WHERE review_record_id = :id AND user_id = :ownerId AND topic_id = :topicId
                    AND evidence_event_id NOT IN (:eventIds)
                """).param("id", id).param("ownerId", target.userId()).param("topicId", target.topicId())
                .param("eventIds", decision.supportingEventIds()).update();
        int linked = jdbc.sql("""
                INSERT INTO review_evidence_links (review_record_id, evidence_event_id, user_id, topic_id)
                SELECT :id, e.id, e.user_id, e.topic_id FROM evidence_events e
                JOIN student_attempts a ON a.id = e.student_attempt_id
                    AND a.user_id = e.user_id AND a.learning_activity_id = e.learning_activity_id
                WHERE e.id IN (:eventIds) AND e.user_id = :ownerId AND e.topic_id = :topicId
                    AND e.subtopic_id IS NOT DISTINCT FROM :subtopicId
                    AND e.concept_key IS NOT DISTINCT FROM :conceptKey
                ON CONFLICT (review_record_id, evidence_event_id) DO UPDATE
                    SET evidence_event_id = EXCLUDED.evidence_event_id
                """).param("id", id).param("eventIds", decision.supportingEventIds())
                .param("ownerId", target.userId()).param("topicId", target.topicId())
                .param("subtopicId", target.subtopicId(), Types.OTHER)
                .param("conceptKey", target.conceptKey(), Types.VARCHAR).update();
        if (linked != decision.supportingEventIds().size()) {
            throw new IllegalStateException("Review decision does not match its supporting evidence.");
        }
    }

    @Override
    public void markStarted(ReviewRecord review, UUID missionId, Instant now) {
        requireOne(jdbc.sql("""
                UPDATE review_records r SET status = 'IN_PROGRESS', updated_at = :now
                FROM study_missions m
                WHERE r.id = :id AND r.user_id = :ownerId AND r.status = 'AVAILABLE' AND r.eligible_at <= :now
                    AND r.completed_at IS NULL
                    AND m.id = :missionId AND m.review_record_id = r.id AND m.user_id = r.user_id
                    AND m.topic_id = r.topic_id AND m.subtopic_id IS NOT DISTINCT FROM r.subtopic_id
                    AND m.status = 'ACTIVE'
                """).param("id", review.id()).param("ownerId", review.target().userId())
                .param("missionId", missionId).param("now", utc(now)).update());
    }

    @Override
    public void finishLinked(UUID ownerId, UUID reviewId, UUID missionId, Status terminalStatus, Instant now) {
        if (terminalStatus != Status.COMPLETED && terminalStatus != Status.CANCELLED) {
            throw new IllegalArgumentException("Linked review requires a terminal status.");
        }
        requireOne(jdbc.sql("""
                UPDATE review_records r SET status = :status, completed_at = :completedAt, updated_at = :now
                FROM study_missions m
                WHERE r.id = :id AND r.user_id = :ownerId AND r.status = 'IN_PROGRESS'
                    AND r.completed_at IS NULL
                    AND m.id = :missionId AND m.review_record_id = r.id AND m.user_id = r.user_id
                    AND m.topic_id = r.topic_id AND m.subtopic_id IS NOT DISTINCT FROM r.subtopic_id
                    AND m.status = :missionStatus
                """).param("id", reviewId).param("ownerId", ownerId).param("missionId", missionId)
                .param("status", terminalStatus.name()).param("now", utc(now))
                .param("missionStatus", terminalStatus == Status.COMPLETED ? "COMPLETED" : "STOPPED")
                .param("completedAt", terminalStatus == Status.COMPLETED ? utc(now) : null,
                        Types.TIMESTAMP_WITH_TIMEZONE).update());
    }

    private static ReviewRecord map(ResultSet row, int rowNumber) throws SQLException {
        String reason = row.getString("reason_code");
        String eventType = row.getString("supporting_event_type");
        return new ReviewRecord(row.getObject("id", UUID.class),
                new Target(row.getObject("user_id", UUID.class), row.getObject("topic_id", UUID.class),
                        row.getObject("subtopic_id", UUID.class), row.getString("concept_key")),
                row.getString("topic_name"), row.getString("subtopic_name"), Status.valueOf(row.getString("status")),
                Priority.valueOf(row.getString("priority")), REASON_CODES.contains(reason) ? Reason.valueOf(reason) : null,
                instant(row, "eligible_at"), instant(row, "scheduled_at"), instant(row, "completed_at"),
                instant(row, "created_at"), instant(row, "updated_at"), row.getObject("mission_id", UUID.class),
                Arrays.stream((String[]) row.getArray("supporting_ids").getArray())
                        .map(UUID::fromString).collect(java.util.stream.Collectors.toUnmodifiableSet()),
                eventType == null ? null : EvidenceEventType.valueOf(eventType));
    }

    private static OffsetDateTime utc(Instant instant) {
        return instant.truncatedTo(ChronoUnit.MICROS).atOffset(ZoneOffset.UTC);
    }

    private static Instant instant(ResultSet row, String column) throws SQLException {
        OffsetDateTime value = row.getObject(column, OffsetDateTime.class);
        return value == null ? null : value.toInstant();
    }

    private static void requireOne(int count) {
        if (count != 1) {
            throw new IllegalStateException("The review did not match the expected persisted state.");
        }
    }
}
