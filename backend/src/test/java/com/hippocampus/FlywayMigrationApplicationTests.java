package com.hippocampus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.util.PSQLException;

import com.hippocampus.testing.PostgresIntegrationTestSupport;

class FlywayMigrationApplicationTests extends PostgresIntegrationTestSupport {

    private static final String REVIEW_OBSERVED_AT = "2026-01-01 09:00:00+00";
    private static final String REVIEW_DUE_AT = "2026-01-02 09:00:00+00";
    private static final String REVIEW_LATER_AT = "2026-01-03 09:00:00+00";
    private static final String REVIEW_OBSERVED_SQL = "TIMESTAMPTZ '" + REVIEW_OBSERVED_AT + "'";

    @BeforeEach
    void resetDatabase() throws SQLException {
        resetPostgresSchema();
    }

    @Test
    void flywayMigratesFreshDatabaseFromZeroAndSecondStartupIsIdempotent() throws Exception {
        assertThat(isPostgresRunning()).isTrue();
        assertThat(postgresMappedPort()).isBetween(1, 65_535);
        assertThat(postgresJdbcUrl())
                .contains(postgresHost())
                .contains(":" + postgresMappedPort() + "/");
        assertDatabaseIsEmpty();

        try (var firstContext = startMigrationApplication()) {
            assertThat(firstContext.isActive()).isTrue();
        }

        assertPostgresMajorVersion(18);
        assertExtensionExists("vector", "0.8.6");
        assertExtensionExists("pg_trgm", "1.6");
        assertSuccessfulFlywayVersion("1");
        assertSuccessfulFlywayVersion("2");
        assertSuccessfulFlywayVersion("3");
        assertSuccessfulFlywayVersion("4");
        assertSuccessfulFlywayVersion("5");
        assertSuccessfulFlywayVersion("6");
        assertSuccessfulFlywayVersion("7");
        assertSuccessfulFlywayVersion("8");
        assertSuccessfulFlywayVersion("9");
        assertSuccessfulFlywayVersion("10");
        assertSuccessfulFlywayVersion("11");
        assertSuccessfulFlywayVersion("12");
        assertSuccessfulFlywayVersion("13");
        assertSuccessfulFlywayVersion("14");
        assertSuccessfulFlywayVersion("15");
        assertSuccessfulFlywayVersion("16");
        assertSuccessfulFlywayVersion("17");
        assertSuccessfulFlywayVersion("18");
        assertSuccessfulFlywayVersion("19");
        assertSuccessfulFlywayVersion("20");
        assertSuccessfulFlywayVersion("21");
        assertSuccessfulFlywayVersion("22");
        assertSuccessfulFlywayVersion("23");
        assertSuccessfulFlywayVersion("24");
        assertSuccessfulFlywayVersion("25");
        assertSuccessfulFlywayVersion("26");
        assertSuccessfulFlywayVersion("27");
        assertSuccessfulFlywayVersion("28");
        assertSuccessfulFlywayVersion("29");
        assertSuccessfulFlywayVersion("30");
        assertSuccessfulFlywayVersion("31");
        assertNoFailedFlywayMigration();
        assertDomainTablesExist();
        assertLearningActivityCompatibilityColumns();
        assertLearningEvidenceSchema();
        assertContextualEvidenceSchema();
        assertReviewSchema();
        assertSpringSessionSchema();
        assertUsersColumnsMatchContract();
        assertUsersPrimaryKey();
        assertUsersEmailUniqueConstraint();
        assertUsersHasNoCheckConstraint();
        assertPasswordCredentialContract();
        assertPasswordCredentialPrimaryKey();
        assertPasswordCredentialForeignKey();
        assertLearningOrganizationSchema();
        assertMaterialFoundationSchema();
        assertMaterialTopicLinkSchema();
        assertProcessingJobSchema();
        assertDocumentStructureSchema();
        assertVisualAssetSchema();
        assertChunkSchema();
        assertEmbeddingSchema();
        assertAiDiagnosticsSchema();

        try (var secondContext = startMigrationApplication()) {
            assertThat(secondContext.isActive()).isTrue();
        }

        assertSuccessfulFlywayVersion("1");
        assertSuccessfulFlywayVersion("2");
        assertSuccessfulFlywayVersion("3");
        assertSuccessfulFlywayVersion("4");
        assertSuccessfulFlywayVersion("5");
        assertSuccessfulFlywayVersion("6");
        assertSuccessfulFlywayVersion("7");
        assertSuccessfulFlywayVersion("8");
        assertSuccessfulFlywayVersion("9");
        assertSuccessfulFlywayVersion("10");
        assertSuccessfulFlywayVersion("11");
        assertSuccessfulFlywayVersion("12");
        assertSuccessfulFlywayVersion("13");
        assertSuccessfulFlywayVersion("14");
        assertSuccessfulFlywayVersion("15");
        assertSuccessfulFlywayVersion("16");
        assertSuccessfulFlywayVersion("17");
        assertSuccessfulFlywayVersion("18");
        assertSuccessfulFlywayVersion("19");
        assertSuccessfulFlywayVersion("20");
        assertSuccessfulFlywayVersion("21");
        assertSuccessfulFlywayVersion("22");
        assertSuccessfulFlywayVersion("23");
        assertSuccessfulFlywayVersion("24");
        assertSuccessfulFlywayVersion("25");
        assertSuccessfulFlywayVersion("26");
        assertSuccessfulFlywayVersion("27");
        assertSuccessfulFlywayVersion("28");
        assertSuccessfulFlywayVersion("29");
        assertSuccessfulFlywayVersion("30");
        assertSuccessfulFlywayVersion("31");
        assertNoFailedFlywayMigration();
        assertDomainTablesExist();
        assertLearningActivityCompatibilityColumns();
        assertLearningEvidenceSchema();
        assertContextualEvidenceSchema();
        assertReviewSchema();
        assertSpringSessionSchema();
        assertLearningOrganizationSchema();
        assertMaterialFoundationSchema();
        assertMaterialTopicLinkSchema();
        assertProcessingJobSchema();
        assertDocumentStructureSchema();
        assertEmbeddingSchema();
        assertAiDiagnosticsSchema();
    }

    @Test
    void v23BackfillsUnambiguousLegacyLearningActivityType() throws Exception {
        try (var context = startMigrationApplicationAtTarget("22")) {
            assertThat(context.isActive()).isTrue();
        }
        UUID activityId = insertLegacyLearningActivity("RETRIEVE");

        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }

        assertThat(learningActivityColumn(activityId, "represented_action_type"))
                .isEqualTo("RETRIEVE");
    }

    @Test
    void v23FailsClosedForAmbiguousLegacyVisualLearningActivity() throws Exception {
        try (var context = startMigrationApplicationAtTarget("22")) {
            assertThat(context.isActive()).isTrue();
        }
        UUID activityId = insertLegacyLearningActivity("VISUAL");

        assertThatThrownBy(FlywayMigrationApplicationTests::startMigrationApplication)
                .hasStackTraceContaining(
                        "V23 cannot safely reconstruct represented pedagogical action for legacy VISUAL learning activities");
        assertThat(learningActivityColumn(activityId, "activity_type")).isEqualTo("VISUAL");
    }

    @Test
    void v24AllowsUnderstandingCheckRepresentedActionToBePersisted() throws Exception {
        try (var context = startMigrationApplicationAtTarget("22")) {
            assertThat(context.isActive()).isTrue();
        }
        UUID activityId = insertLegacyLearningActivity("RETRIEVE");

        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        UPDATE learning_activities
                        SET represented_action_type = 'UNDERSTANDING_CHECK'
                        WHERE id = ?
                        """)) {
            statement.setObject(1, activityId);
            assertThat(statement.executeUpdate()).isOne();
        }

        assertThat(learningActivityColumn(activityId, "represented_action_type"))
                .isEqualTo("UNDERSTANDING_CHECK");
        assertCheckConstraintContains(
                "learning_activities", "chk_learning_activities_represented_action_type",
                "UNDERSTAND", "UNDERSTANDING_CHECK", "RETRIEVE", "CONNECT", "APPLY",
                "HINT", "PREREQUISITE_SUPPORT", "FEEDBACK", "REFLECT");
    }

    @Test
    void v27RetainsV26EvidenceAndEnforcesContextualEvidenceProvenance() throws Exception {
        try (var context = startMigrationApplicationAtTarget("26")) {
            assertThat(context.isActive()).isTrue();
        }
        MigrationActivity activity = insertMigrationActivity("RETRIEVE", true);
        MigrationActivity otherOwner = insertMigrationActivity("RETRIEVE", true);
        UUID otherTopicId = UUID.randomUUID();
        UUID otherMissionId = UUID.randomUUID();
        UUID firstEventId = UUID.randomUUID();
        UUID lastEventId = UUID.randomUUID();
        UUID otherOwnerEventId = UUID.randomUUID();
        UUID otherTopicEventId = UUID.randomUUID();
        UUID projectionId = UUID.randomUUID();

        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO topics (id, subject_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Other topic', 'ACTIVE', now(), now())
                    """.formatted(otherTopicId, activity.subjectId()));
            statement.executeUpdate("""
                    INSERT INTO study_missions (id, user_id, topic_id, status, grounding_mode, created_at, updated_at)
                    VALUES ('%s', '%s', '%s', 'ACTIVE', 'STRICT_SOURCE', now(), now())
                    """.formatted(otherMissionId, otherOwner.userId(), otherOwner.topicId()));
            statement.executeUpdate(evidenceEventInsert(
                    firstEventId, activity.userId(), activity.topicId(), null, null, activity.activityId()));
            statement.executeUpdate(evidenceEventInsert(
                    lastEventId, activity.userId(), activity.topicId(), null, null, activity.activityId()));
            // V26 permits these fixtures. V27 must enforce each component of the new evidence links.
            statement.executeUpdate(evidenceEventInsert(
                    otherOwnerEventId, otherOwner.userId(), activity.topicId(), null, null, activity.activityId()));
            statement.executeUpdate(evidenceEventInsert(
                    otherTopicEventId, activity.userId(), otherTopicId, null, null, activity.activityId()));
            statement.executeUpdate("""
                    INSERT INTO learning_evidence (id, user_id, topic_id, evidence_dimension, state, updated_at)
                    VALUES ('%s', '%s', '%s', 'RETRIEVAL', 'DEVELOPING', now())
                    """.formatted(projectionId, activity.userId(), activity.topicId()));
        }

        try (var context = startMigrationApplicationAtTarget("27")) {
            assertThat(context.isActive()).isTrue();
        }
        assertSuccessfulFlywayVersion("27");

        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            try (var rows = statement.executeQuery("SELECT id FROM evidence_events")) {
                var eventIds = new ArrayList<UUID>();
                while (rows.next()) {
                    eventIds.add(rows.getObject("id", UUID.class));
                }
                assertThat(eventIds).containsExactlyInAnyOrder(
                        firstEventId, lastEventId, otherOwnerEventId, otherTopicEventId);
            }
            try (var rows = statement.executeQuery("SELECT id, state, supporting_event_count FROM learning_evidence")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getObject("id", UUID.class)).isEqualTo(projectionId);
                assertThat(rows.getString("state")).isEqualTo("DEVELOPING");
                assertThat(rows.getInt("supporting_event_count")).isZero();
                assertThat(rows.next()).isFalse();
            }

            assertMisconceptionPersistence(
                    statement, activity, firstEventId, lastEventId, otherOwnerEventId, otherTopicEventId);
            assertReflectionPersistence(statement, otherOwner, activity.userId(), otherMissionId);
        }
    }

    @Test
    void v28PreservesV27MissionsAttemptsAndEvidence() throws Exception {
        try (var context = startMigrationApplicationAtTarget("27")) {
            assertThat(context.isActive()).isTrue();
        }
        MigrationActivity activity = insertMigrationActivity("RETRIEVE", true, REVIEW_OBSERVED_SQL);
        List<String> preservedTables = List.of("study_missions", "student_attempts", "evidence_events",
                "learning_evidence", "misconception_evidence", "reflection_evidence");
        var before = new ArrayList<String>();
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            UUID eventId = insertRetrievalEvidence(statement, activity, 1);
            assertThat(statement.executeUpdate("""
                    INSERT INTO learning_evidence (id, user_id, topic_id, evidence_dimension, state,
                        supporting_event_count, last_observed_at, updated_at)
                    VALUES ('%s', '%s', '%s', 'RETRIEVAL', 'INSUFFICIENT_EVIDENCE', 1, '%s', '%s')
                    """.formatted(UUID.randomUUID(), activity.userId(), activity.topicId(),
                    REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
            assertThat(statement.executeUpdate("""
                    INSERT INTO misconception_evidence (id, user_id, topic_id, description, status,
                        first_observed_event_id, last_observed_event_id, first_observed_at, last_observed_at,
                        created_at, updated_at)
                    VALUES ('%s', '%s', '%s', 'Confused the posterior cord with a terminal branch.', 'POSSIBLE',
                        '%s', '%s', '%s', '%s', '%s', '%s')
                    """.formatted(UUID.randomUUID(), activity.userId(), activity.topicId(), eventId, eventId,
                    REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
            assertThat(statement.executeUpdate("""
                    INSERT INTO reflection_evidence (id, user_id, study_mission_id, remaining_confusion, created_at)
                    VALUES ('%s', '%s', '%s', 'Still unsure about the posterior cord.', '%s')
                    """.formatted(UUID.randomUUID(), activity.userId(), activity.missionId(), REVIEW_OBSERVED_AT)))
                    .isOne();
            for (String table : preservedTables) {
                before.add(singleLegacyRow(statement, table));
            }
        }

        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }
        assertSuccessfulFlywayVersion("28");
        assertSuccessfulFlywayVersion("29");
        assertSuccessfulFlywayVersion("30");
        assertSuccessfulFlywayVersion("31");
        assertNoFailedFlywayMigration();
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            var after = new ArrayList<String>();
            for (String table : preservedTables) {
                after.add(singleLegacyRow(statement, table));
            }
            assertThat(after).containsExactlyElementsOf(before);
            try (var rows = statement.executeQuery("SELECT review_record_id FROM study_missions")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getObject(1)).isNull();
                assertThat(rows.next()).isFalse();
            }
            try (var rows = statement.executeQuery("""
                    SELECT (SELECT count(*) FROM review_records), (SELECT count(*) FROM review_evidence_links)
                    """)) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong(1)).isZero();
                assertThat(rows.getLong(2)).isZero();
            }
        }
    }

    @Test
    void reviewRecordsEnforceVocabularyAndOptionalSubtopicScope() throws Exception {
        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }
        MigrationActivity activity = insertMigrationActivity("RETRIEVE", true, REVIEW_OBSERVED_SQL);
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            MigrationActivity otherTopic = insertActivityInAnotherTopic(statement, activity);
            UUID subtopicId = insertReviewSubtopic(statement, activity.topicId());
            UUID otherSubtopicId = insertReviewSubtopic(statement, otherTopic.topicId());
            UUID completedReview = UUID.randomUUID();
            assertThat(statement.executeUpdate("""
                    INSERT INTO review_records (id, user_id, topic_id, subtopic_id, concept_key, status, priority,
                        reason_code, eligible_at, scheduled_at, completed_at, created_at, updated_at)
                    VALUES ('%s', '%s', '%s', '%s', 'posterior-cord', 'COMPLETED', 'LOW',
                        'RETRIEVAL_OBSERVED', '%s', '%s', '%s', '%s', '%s')
                    """.formatted(completedReview, activity.userId(), activity.topicId(), subtopicId,
                    REVIEW_DUE_AT, REVIEW_DUE_AT, REVIEW_LATER_AT, REVIEW_OBSERVED_AT, REVIEW_LATER_AT))).isOne();
            UUID pendingReview = insertReview(statement, activity, "PENDING", REVIEW_DUE_AT);
            insertReview(statement, activity, "IN_PROGRESS", REVIEW_DUE_AT);
            insertReview(statement, activity, "CANCELLED", REVIEW_DUE_AT);
            try (var rows = statement.executeQuery("""
                    SELECT id, subtopic_id, concept_key, scheduled_at, completed_at
                    FROM review_records WHERE id IN ('%s', '%s') ORDER BY status
                    """.formatted(completedReview, pendingReview))) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getObject("id", UUID.class)).isEqualTo(completedReview);
                assertThat(rows.getObject("subtopic_id", UUID.class)).isEqualTo(subtopicId);
                assertThat(rows.getString("concept_key")).isEqualTo("posterior-cord");
                assertThat(rows.getObject("scheduled_at", OffsetDateTime.class))
                        .isEqualTo(OffsetDateTime.parse("2026-01-02T09:00:00Z"));
                assertThat(rows.getObject("completed_at", OffsetDateTime.class))
                        .isEqualTo(OffsetDateTime.parse("2026-01-03T09:00:00Z"));
                assertThat(rows.next()).isTrue();
                assertThat(rows.getObject("id", UUID.class)).isEqualTo(pendingReview);
                assertThat(rows.getObject("subtopic_id")).isNull();
                assertThat(rows.getString("concept_key")).isNull();
                assertThat(rows.getObject("scheduled_at")).isNull();
                assertThat(rows.getObject("completed_at")).isNull();
                assertThat(rows.next()).isFalse();
            }

            String updateReview = "UPDATE review_records SET %s WHERE id = '" + pendingReview + "'";
            assertThat(statement.executeUpdate(updateReview.formatted("priority = 'HIGH'"))).isOne();
            assertSqlConstraint(statement, updateReview.formatted("status = 'UNKNOWN'"),
                    "23514", "chk_review_records_status");
            assertSqlConstraint(statement, updateReview.formatted("priority = 'URGENT'"),
                    "23514", "chk_review_records_priority");
            for (String blankReason : List.of("''", "E'  \t\n\r'")) {
                assertSqlConstraint(statement, updateReview.formatted("reason_code = " + blankReason),
                        "23514", "chk_review_records_reason_code");
            }
            assertSqlState(statement, updateReview.formatted("reason_code = NULL"), "23502");
            assertSqlConstraint(statement, updateReview.formatted("subtopic_id = '" + otherSubtopicId + "'"),
                    "23503", "fk_review_records_subtopic_same_topic");
        }
    }

    @Test
    void reviewLinksAndMissionAssociationsPreserveOwnershipAndEvidenceHistory() throws Exception {
        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }
        MigrationActivity activity = insertMigrationActivity("RETRIEVE", true, REVIEW_OBSERVED_SQL);
        MigrationActivity otherOwner = insertMigrationActivity("RETRIEVE", true, REVIEW_OBSERVED_SQL);
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            MigrationActivity otherTopic = insertActivityInAnotherTopic(statement, activity);
            UUID firstEvent = insertRetrievalEvidence(statement, activity, 1);
            UUID secondEvent = insertRetrievalEvidence(statement, activity, 2);
            UUID otherOwnerEvent = insertRetrievalEvidence(statement, otherOwner, 1);
            UUID otherTopicEvent = insertRetrievalEvidence(statement, otherTopic, 1);
            UUID review = insertReview(statement, activity, "AVAILABLE", REVIEW_DUE_AT);
            UUID foreignReview = insertReview(statement, otherOwner, "AVAILABLE", REVIEW_DUE_AT);
            UUID futureReview = insertReview(statement, activity, "AVAILABLE", REVIEW_LATER_AT);
            UUID cancelledReview = insertReview(statement, activity, "CANCELLED", REVIEW_DUE_AT);
            UUID missionReview = insertReview(statement, activity, "PENDING", REVIEW_DUE_AT);
            insertReview(statement, activity, "AVAILABLE", REVIEW_DUE_AT); // No supporting evidence.

            String firstLink = reviewLinkInsert(activity, review, firstEvent);
            assertThat(statement.executeUpdate(firstLink)).isOne();
            assertThat(statement.executeUpdate(reviewLinkInsert(activity, review, secondEvent))).isOne();
            assertThat(statement.executeUpdate(reviewLinkInsert(otherOwner, foreignReview, otherOwnerEvent))).isOne();
            assertThat(statement.executeUpdate(reviewLinkInsert(activity, futureReview, firstEvent))).isOne();
            assertThat(statement.executeUpdate(reviewLinkInsert(activity, cancelledReview, firstEvent))).isOne();
            assertSqlConstraint(statement, firstLink, "23505", "pk_review_evidence_links");
            assertSqlConstraint(statement, reviewLinkInsert(activity, UUID.randomUUID(), firstEvent),
                    "23503", "fk_review_evidence_links_review");
            assertSqlConstraint(statement, reviewLinkInsert(otherOwner, review, otherOwnerEvent),
                    "23503", "fk_review_evidence_links_review");
            assertSqlConstraint(statement, reviewLinkInsert(otherTopic, review, otherTopicEvent),
                    "23503", "fk_review_evidence_links_review");
            for (UUID invalidEvent : List.of(UUID.randomUUID(), otherOwnerEvent, otherTopicEvent)) {
                assertSqlConstraint(statement, reviewLinkInsert(activity, review, invalidEvent),
                        "23503", "fk_review_evidence_links_event");
            }

            UUID ordinaryMission = UUID.randomUUID();
            assertThat(statement.executeUpdate("""
                    INSERT INTO study_missions (id, user_id, topic_id, status, grounding_mode, created_at, updated_at)
                    VALUES ('%s', '%s', '%s', 'PLANNED', 'STRICT_SOURCE', '%s', '%s')
                    """.formatted(ordinaryMission, activity.userId(), activity.topicId(),
                    REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
            for (UUID invalidMission : List.of(otherOwner.missionId(), otherTopic.missionId())) {
                assertSqlConstraint(statement, associateReviewWithMission(invalidMission, missionReview),
                        "23503", "fk_study_missions_review_record");
            }
            assertSqlConstraint(statement, associateReviewWithMission(activity.missionId(), UUID.randomUUID()),
                    "23503", "fk_study_missions_review_record");
            assertThat(statement.executeUpdate(associateReviewWithMission(activity.missionId(), missionReview))).isOne();
            assertSqlConstraint(statement, associateReviewWithMission(ordinaryMission, missionReview),
                    "23505", "uq_study_missions_review_record");
            assertRestrictedDelete(statement, "review_records", missionReview, "fk_study_missions_review_record");
            assertRestrictedDelete(statement, "review_records", review, "fk_review_evidence_links_review");
            assertRestrictedDelete(statement, "evidence_events", firstEvent, "fk_review_evidence_links_event");
            try (var rows = statement.executeQuery("""
                    SELECT review_record_id, status FROM study_missions
                    WHERE id IN ('%s', '%s') ORDER BY status
                    """.formatted(activity.missionId(), ordinaryMission))) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString("status")).isEqualTo("ACTIVE");
                assertThat(rows.getObject("review_record_id", UUID.class)).isEqualTo(missionReview);
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString("status")).isEqualTo("PLANNED");
                assertThat(rows.getObject("review_record_id")).isNull();
                assertThat(rows.next()).isFalse();
            }

            assertDueReviewIds(connection, activity.userId(), review);
            assertDueReviewIds(connection, otherOwner.userId(), foreignReview);
        }
    }

    private static String singleLegacyRow(Statement statement, String table) throws SQLException {
        // Ignore V28's new column so the same snapshot works on both sides of the upgrade.
        try (var rows = statement.executeQuery("SELECT to_jsonb(r) - 'review_record_id' FROM " + table + " r")) {
            assertThat(rows.next()).as("%s contains its legacy row", table).isTrue();
            String snapshot = rows.getString(1);
            assertThat(rows.next()).as("%s contains only its legacy row", table).isFalse();
            return snapshot;
        }
    }

    private static void assertSqlConstraint(Statement statement, String sql, String state, String constraint) {
        assertThatThrownBy(() -> statement.executeUpdate(sql))
                .isInstanceOfSatisfying(PSQLException.class, exception -> {
                    assertThat(exception.getSQLState()).isEqualTo(state);
                    var serverError = exception.getServerErrorMessage();
                    assertThat(serverError).isNotNull();
                    assertThat(serverError.getConstraint()).isEqualTo(constraint);
                });
    }

    private static MigrationActivity insertActivityInAnotherTopic(Statement statement, MigrationActivity activity)
            throws SQLException {
        UUID topicId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        UUID activityId = UUID.randomUUID();
        assertThat(statement.executeUpdate("""
                INSERT INTO topics (id, subject_id, name, status, created_at, updated_at)
                VALUES ('%s', '%s', 'Another topic', 'ACTIVE', '%s', '%s')
                """.formatted(topicId, activity.subjectId(), REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
        assertThat(statement.executeUpdate("""
                INSERT INTO study_missions (id, user_id, topic_id, status, grounding_mode, created_at, updated_at)
                VALUES ('%s', '%s', '%s', 'ACTIVE', 'STRICT_SOURCE', '%s', '%s')
                """.formatted(missionId, activity.userId(), topicId, REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
        assertThat(statement.executeUpdate("""
                INSERT INTO learning_activities (id, study_mission_id, activity_type, represented_action_type,
                    status, sequence_number, created_at)
                VALUES ('%s', '%s', 'RETRIEVE', 'RETRIEVE', 'COMPLETED', 1, '%s')
                """.formatted(activityId, missionId, REVIEW_OBSERVED_AT))).isOne();
        return new MigrationActivity(activity.userId(), activity.subjectId(), topicId, missionId, activityId);
    }

    private static UUID insertReviewSubtopic(Statement statement, UUID topicId) throws SQLException {
        UUID subtopicId = UUID.randomUUID();
        assertThat(statement.executeUpdate("""
                INSERT INTO subtopics (id, topic_id, name, status, created_at, updated_at)
                VALUES ('%s', '%s', 'Review subtopic', 'ACTIVE', '%s', '%s')
                """.formatted(subtopicId, topicId, REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
        return subtopicId;
    }

    private static UUID insertRetrievalEvidence(Statement statement, MigrationActivity activity, int attemptNumber)
            throws SQLException {
        UUID attemptId = UUID.randomUUID();
        UUID eventId = UUID.randomUUID();
        assertThat(statement.executeUpdate("""
                INSERT INTO student_attempts (id, user_id, learning_activity_id, attempt_number, response_text,
                    submitted_at, evaluation_status, deterministic_result, created_at)
                VALUES ('%s', '%s', '%s', %d, 'option-b', '%s', 'INCORRECT', 'INCORRECT', '%s')
                """.formatted(attemptId, activity.userId(), activity.activityId(), attemptNumber,
                REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
        assertThat(statement.executeUpdate("""
                INSERT INTO evidence_events (id, user_id, topic_id, student_attempt_id, learning_activity_id,
                    event_type, outcome, occurred_at, created_at)
                VALUES ('%s', '%s', '%s', '%s', '%s', 'RETRIEVAL_ATTEMPT', 'INCORRECT', '%s', '%s')
                """.formatted(eventId, activity.userId(), activity.topicId(), attemptId, activity.activityId(),
                REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
        return eventId;
    }

    private static UUID insertReview(Statement statement, MigrationActivity activity, String status, String eligibleAt)
            throws SQLException {
        UUID reviewId = UUID.randomUUID();
        assertThat(statement.executeUpdate("""
                INSERT INTO review_records (id, user_id, topic_id, status, priority, reason_code,
                    eligible_at, created_at, updated_at)
                VALUES ('%s', '%s', '%s', '%s', 'MEDIUM', 'RETRIEVAL_OBSERVED', '%s', '%s', '%s')
                """.formatted(reviewId, activity.userId(), activity.topicId(), status,
                eligibleAt, REVIEW_OBSERVED_AT, REVIEW_OBSERVED_AT))).isOne();
        return reviewId;
    }

    private static String reviewLinkInsert(MigrationActivity activity, UUID reviewId, UUID eventId) {
        return """
                INSERT INTO review_evidence_links (review_record_id, evidence_event_id, user_id, topic_id)
                VALUES ('%s', '%s', '%s', '%s')
                """.formatted(reviewId, eventId, activity.userId(), activity.topicId());
    }

    private static String associateReviewWithMission(UUID missionId, UUID reviewId) {
        return "UPDATE study_missions SET review_record_id = '" + reviewId + "' WHERE id = '" + missionId + "'";
    }

    private static void assertDueReviewIds(Connection connection, UUID ownerId, UUID expectedReview)
            throws SQLException {
        try (var query = connection.prepareStatement("""
                SELECT r.id
                FROM review_records r
                JOIN topics t ON t.id = r.topic_id
                JOIN subjects s ON s.id = t.subject_id AND s.user_id = r.user_id
                WHERE s.user_id = ? AND r.status = 'AVAILABLE' AND r.eligible_at <= CAST(? AS timestamptz)
                  AND EXISTS (SELECT 1 FROM review_evidence_links l WHERE l.review_record_id = r.id)
                """)) {
            query.setObject(1, ownerId);
            query.setString(2, REVIEW_DUE_AT);
            try (var rows = query.executeQuery()) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getObject("id", UUID.class)).isEqualTo(expectedReview);
                assertThat(rows.next()).isFalse();
            }
        }
    }

    private static void assertMisconceptionPersistence(Statement statement, MigrationActivity activity,
            UUID firstEventId, UUID lastEventId, UUID otherOwnerEventId, UUID otherTopicEventId) throws SQLException {
        String observationTime = "TIMESTAMPTZ '2026-01-01 00:00:00+00'";
        assertThat(statement.executeUpdate(misconceptionInsert(
                activity, firstEventId, lastEventId, "DEFAULT", observationTime, "NULL"))).isOne();
        assertThat(statement.executeUpdate(misconceptionInsert(
                activity, firstEventId, lastEventId, "'ACTIVE'", observationTime, "NULL"))).isOne();
        assertThat(statement.executeUpdate(misconceptionInsert(
                activity, firstEventId, lastEventId, "'RESOLVED'", observationTime, observationTime))).isOne();

        assertSqlState(statement, misconceptionInsert(
                activity, firstEventId, lastEventId, "'UNKNOWN'", observationTime, "NULL"), "23514");
        assertSqlState(statement, misconceptionInsert(
                activity, firstEventId, lastEventId, "DEFAULT",
                "TIMESTAMPTZ '2025-12-31 00:00:00+00'", "NULL"), "23514");
        for (UUID invalidEventId : List.of(UUID.randomUUID(), otherOwnerEventId, otherTopicEventId)) {
            assertSqlState(statement, misconceptionInsert(
                    activity, invalidEventId, lastEventId, "DEFAULT", observationTime, "NULL"), "23503");
            assertSqlState(statement, misconceptionInsert(
                    activity, firstEventId, invalidEventId, "DEFAULT", observationTime, "NULL"), "23503");
        }
        assertRestrictedDelete(statement, "evidence_events", firstEventId, "fk_misconception_evidence_first_event");
        assertRestrictedDelete(statement, "evidence_events", lastEventId, "fk_misconception_evidence_last_event");

        try (var rows = statement.executeQuery("""
                SELECT status, concept_key, resolved_at, first_observed_event_id, last_observed_event_id
                FROM misconception_evidence
                ORDER BY status
                """)) {
            for (String status : List.of("ACTIVE", "POSSIBLE", "RESOLVED")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getString("status")).isEqualTo(status);
                assertThat(rows.getString("concept_key")).isNull();
                assertThat(rows.getObject("resolved_at") != null).isEqualTo(status.equals("RESOLVED"));
                assertThat(rows.getObject("first_observed_event_id", UUID.class)).isEqualTo(firstEventId);
                assertThat(rows.getObject("last_observed_event_id", UUID.class)).isEqualTo(lastEventId);
            }
            assertThat(rows.next()).isFalse();
        }
    }

    private static String misconceptionInsert(MigrationActivity activity, UUID firstEventId, UUID lastEventId,
            String status, String lastObservedAt, String resolvedAt) {
        return """
                INSERT INTO misconception_evidence (
                    id, user_id, topic_id, description, status, first_observed_event_id, last_observed_event_id,
                    first_observed_at, last_observed_at, resolved_at, created_at, updated_at)
                VALUES ('%s', '%s', '%s', 'Observed confusion', %s, '%s', '%s',
                    TIMESTAMPTZ '2026-01-01 00:00:00+00', %s, %s, now(), now())
                """.formatted(UUID.randomUUID(), activity.userId(), activity.topicId(),
                status, firstEventId, lastEventId, lastObservedAt, resolvedAt);
    }

    private static void assertReflectionPersistence(Statement statement, MigrationActivity activity,
            UUID otherOwnerId, UUID otherMissionId) throws SQLException {
        assertThat(statement.executeUpdate(reflectionInsert(
                activity.userId(), activity.missionId(), activity.activityId()))).isOne();
        assertThat(statement.executeUpdate(reflectionInsert(
                activity.userId(), otherMissionId, null))).isOne();
        assertSqlState(statement, reflectionInsert(otherOwnerId, activity.missionId(), null), "23503");
        assertSqlState(statement, reflectionInsert(activity.userId(), otherMissionId, activity.activityId()), "23503");
        assertRestrictedDelete(statement, "learning_activities", activity.activityId(), "fk_reflection_evidence_activity");
        assertRestrictedDelete(statement, "study_missions", otherMissionId, "fk_reflection_evidence_mission");

        try (var rows = statement.executeQuery("SELECT study_mission_id, learning_activity_id FROM reflection_evidence")) {
            var missions = new ArrayList<UUID>();
            while (rows.next()) {
                UUID missionId = rows.getObject("study_mission_id", UUID.class);
                missions.add(missionId);
                assertThat(rows.getObject("learning_activity_id", UUID.class))
                        .isEqualTo(missionId.equals(activity.missionId()) ? activity.activityId() : null);
            }
            assertThat(missions).containsExactlyInAnyOrder(activity.missionId(), otherMissionId);
        }
    }

    private static String reflectionInsert(UUID userId, UUID missionId, UUID activityId) {
        String activityValue = activityId == null ? "NULL" : "'" + activityId + "'";
        return """
                INSERT INTO reflection_evidence (id, user_id, study_mission_id, learning_activity_id, created_at)
                VALUES ('%s', '%s', '%s', %s, now())
                """.formatted(UUID.randomUUID(), userId, missionId, activityValue);
    }

    private static void assertRestrictedDelete(Statement statement, String table, UUID id, String constraint)
            throws SQLException {
        String target = table + " WHERE id = '" + id + "'";
        assertSqlConstraint(statement, "DELETE FROM " + target, "23001", constraint);
        try (var rows = statement.executeQuery("SELECT id FROM " + target)) {
            assertThat(rows.next()).isTrue();
            assertThat(rows.getObject("id", UUID.class)).isEqualTo(id);
            assertThat(rows.next()).isFalse();
        }
    }

    private static void assertSqlState(Statement statement, String sql, String expectedState) {
        assertThatThrownBy(() -> statement.executeUpdate(sql))
                .isInstanceOfSatisfying(SQLException.class,
                        exception -> assertThat(exception.getSQLState()).isEqualTo(expectedState));
    }

    @Test
    void learningEvidenceIntegrityConstraintsAreEnforcedByPostgres() throws Exception {
        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }

        UUID userId = UUID.randomUUID();
        UUID subjectId = UUID.randomUUID();
        UUID topicId = UUID.randomUUID();
        UUID otherTopicId = UUID.randomUUID();
        UUID subtopicId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        UUID objectiveId = UUID.randomUUID();
        UUID activityId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        UUID evidenceEventId = UUID.randomUUID();

        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO users (id, email, status, created_at, updated_at)
                    VALUES ('%s', '%s@example.test', 'ACTIVE', now(), now())
                    """.formatted(userId, userId));
            statement.executeUpdate("""
                    INSERT INTO subjects (id, user_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Evidence subject', 'ACTIVE', now(), now())
                    """.formatted(subjectId, userId));
            statement.executeUpdate("""
                    INSERT INTO topics (id, subject_id, name, status, created_at, updated_at)
                    VALUES
                        ('%s', '%s', 'Evidence topic', 'ACTIVE', now(), now()),
                        ('%s', '%s', 'Other evidence topic', 'ACTIVE', now(), now())
                    """.formatted(topicId, subjectId, otherTopicId, subjectId));
            statement.executeUpdate("""
                    INSERT INTO subtopics (id, topic_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Evidence subtopic', 'ACTIVE', now(), now())
                    """.formatted(subtopicId, topicId));
            statement.executeUpdate("""
                    INSERT INTO study_missions (
                        id, user_id, topic_id, status, grounding_mode, created_at, updated_at)
                    VALUES ('%s', '%s', '%s', 'ACTIVE', 'STRICT_SOURCE', now(), now())
                    """.formatted(missionId, userId, topicId));
            statement.executeUpdate("""
                    INSERT INTO learning_objectives (
                        id, study_mission_id, objective_text, status, created_at)
                    VALUES ('%s', '%s', 'Evidence objective', 'ACTIVE', now())
                    """.formatted(objectiveId, missionId));
            statement.executeUpdate("""
                    INSERT INTO learning_activities (
                        id, study_mission_id, learning_objective_id, activity_type,
                        status, sequence_number, source_required, created_at,
                        represented_action_type)
                    VALUES ('%s', '%s', '%s', 'RETRIEVE', 'COMPLETED', 1, false, now(),
                            'RETRIEVE')
                    """.formatted(activityId, missionId, objectiveId));
            statement.executeUpdate("""
                    INSERT INTO student_attempts (
                        id, user_id, learning_activity_id, attempt_number, submitted_at,
                        evaluation_status, created_at)
                    VALUES ('%s', '%s', '%s', 1, now(), 'VALIDATED', now())
                    """.formatted(attemptId, userId, activityId));
            statement.executeUpdate(evidenceEventInsert(
                    evidenceEventId, userId, topicId, subtopicId, attemptId, activityId));

            assertThatThrownBy(() -> statement.executeUpdate(
                    "DELETE FROM student_attempts WHERE id = '" + attemptId + "'"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(evidenceEventInsert(
                    UUID.randomUUID(), userId, topicId, subtopicId, UUID.randomUUID(), activityId)))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(evidenceEventInsert(
                    UUID.randomUUID(), userId, topicId, subtopicId, null, UUID.randomUUID())))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(evidenceEventInsert(
                    UUID.randomUUID(), userId, otherTopicId, subtopicId, attemptId, activityId)))
                    .isInstanceOf(SQLException.class);

            statement.executeUpdate(learningEvidenceInsert(
                    UUID.randomUUID(), userId, topicId, subtopicId,
                    "RETRIEVAL", "DEVELOPING", null));
            assertThatThrownBy(() -> statement.executeUpdate(learningEvidenceInsert(
                    UUID.randomUUID(), userId, topicId, subtopicId,
                    "RETRIEVAL", "DEVELOPING", 1)))
                    .isInstanceOf(SQLException.class);
            statement.executeUpdate("""
                    INSERT INTO learning_evidence (
                        id, user_id, topic_id, subtopic_id, concept_key,
                        evidence_dimension, state, updated_at)
                    VALUES ('%s', '%s', '%s', NULL, NULL,
                            'CONNECTION', 'INSUFFICIENT_EVIDENCE', now())
                    """.formatted(UUID.randomUUID(), userId, topicId));
            assertThatThrownBy(() -> statement.executeUpdate("""
                    INSERT INTO learning_evidence (
                        id, user_id, topic_id, subtopic_id, concept_key,
                        evidence_dimension, state, updated_at)
                    VALUES ('%s', '%s', '%s', NULL, NULL,
                            'CONNECTION', 'INSUFFICIENT_EVIDENCE', now())
                    """.formatted(UUID.randomUUID(), userId, topicId)))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(learningEvidenceInsert(
                    UUID.randomUUID(), userId, otherTopicId, subtopicId,
                    "RETRIEVAL", "DEVELOPING", 1)))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(learningEvidenceInsert(
                    UUID.randomUUID(), userId, topicId, subtopicId,
                    "INVALID", "DEVELOPING", 1)))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(learningEvidenceInsert(
                    UUID.randomUUID(), userId, topicId, subtopicId,
                    "RETRIEVAL", "INVALID", 1)))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(learningEvidenceInsert(
                    UUID.randomUUID(), userId, topicId, subtopicId,
                    "RETRIEVAL", "DEVELOPING", -1)))
                    .isInstanceOf(SQLException.class);
        }
    }

    @Test
    void embeddingConstraintsAreEnforcedByPostgres() throws Exception {
        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }

        UUID chunkId = insertChunk();
        UUID threeDimensionGeneration = UUID.randomUUID();
        UUID fourDimensionGeneration = UUID.randomUUID();
        UUID threeDimensionEmbedding = UUID.randomUUID();

        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            for (String status : List.of("BUILDING", "ACTIVE", "INACTIVE", "FAILED")) {
                statement.executeUpdate(indexGenerationInsert(UUID.randomUUID(), 3, status));
            }
            assertThatThrownBy(() -> statement.executeUpdate(
                    indexGenerationInsert(UUID.randomUUID(), 3, "INVALID")))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(
                    indexGenerationInsert(UUID.randomUUID(), 0, "BUILDING")))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(
                    indexGenerationInsert(UUID.randomUUID(), -1, "BUILDING")))
                    .isInstanceOf(SQLException.class);

            statement.executeUpdate(indexGenerationInsert(threeDimensionGeneration, 3, "BUILDING"));
            statement.executeUpdate(indexGenerationInsert(fourDimensionGeneration, 4, "BUILDING"));

            statement.executeUpdate(chunkEmbeddingInsert(
                    threeDimensionEmbedding, chunkId, threeDimensionGeneration, "[1,2,3]"));
            assertThatThrownBy(() -> statement.executeUpdate(chunkEmbeddingInsert(
                    UUID.randomUUID(), chunkId, fourDimensionGeneration, "[1,2,3]")))
                    .isInstanceOf(SQLException.class);

            statement.executeUpdate(chunkEmbeddingInsert(
                    UUID.randomUUID(), chunkId, fourDimensionGeneration, "[1,2,3,4]"));
            assertThatThrownBy(() -> statement.executeUpdate(chunkEmbeddingInsert(
                    UUID.randomUUID(), chunkId, threeDimensionGeneration, "[4,5,6]")))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate("""
                    UPDATE chunk_embeddings
                       SET embedding = '[1,2,3,4]'::vector
                     WHERE id = '%s'
                    """.formatted(threeDimensionEmbedding)))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate("""
                    UPDATE index_generations
                       SET embedding_dimension = 4
                     WHERE id = '%s'
                    """.formatted(threeDimensionGeneration)))
                    .isInstanceOf(SQLException.class);

            try (var result = statement.executeQuery("""
                    SELECT index_generation_id, vector_dims(embedding) AS dimensions
                      FROM chunk_embeddings
                     WHERE chunk_id = '%s'
                     ORDER BY index_generation_id
                    """.formatted(chunkId))) {
                var dimensions = new ArrayList<Integer>();
                while (result.next()) dimensions.add(result.getInt("dimensions"));
                assertThat(dimensions).containsExactlyInAnyOrder(3, 4);
            }
        }
    }

    @Test
    void committedEmbeddingWritePreventsConcurrentInvalidDimensionChange() throws Exception {
        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }

        UUID chunkId = insertChunk();
        UUID generationId = UUID.randomUUID();
        insertIndexGeneration(generationId, 3);

        try (var embeddingConnection = openPostgresConnection();
                var dimensionConnection = openPostgresConnection()) {
            embeddingConnection.setAutoCommit(false);
            dimensionConnection.setAutoCommit(false);

            try (var embeddingStatement = embeddingConnection.createStatement();
                    var dimensionStatement = dimensionConnection.createStatement()) {
                embeddingStatement.executeUpdate(chunkEmbeddingInsert(
                        UUID.randomUUID(), chunkId, generationId, "[1,2,3]"));
                dimensionStatement.execute("SET LOCAL lock_timeout = '250ms'");

                assertThatThrownBy(() -> dimensionStatement.executeUpdate("""
                        UPDATE index_generations
                           SET embedding_dimension = 4
                         WHERE id = '%s'
                        """.formatted(generationId)))
                        .isInstanceOf(SQLException.class)
                        .satisfies(error -> assertThat(((SQLException) error).getSQLState())
                                .isEqualTo("55P03"));

                dimensionConnection.rollback();
                embeddingConnection.commit();
            }
        }

        assertEmbeddingDimensionsMatchGeneration(generationId, 3, 1);
    }

    @Test
    void committedDimensionChangePreventsConcurrentInvalidEmbeddingWrite() throws Exception {
        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }

        UUID chunkId = insertChunk();
        UUID generationId = UUID.randomUUID();
        insertIndexGeneration(generationId, 3);

        try (var dimensionConnection = openPostgresConnection();
                var embeddingConnection = openPostgresConnection()) {
            dimensionConnection.setAutoCommit(false);
            embeddingConnection.setAutoCommit(false);

            try (var dimensionStatement = dimensionConnection.createStatement();
                    var embeddingStatement = embeddingConnection.createStatement()) {
                dimensionStatement.executeUpdate("""
                        UPDATE index_generations
                           SET embedding_dimension = 4
                         WHERE id = '%s'
                        """.formatted(generationId));
                embeddingStatement.execute("SET LOCAL lock_timeout = '250ms'");

                assertThatThrownBy(() -> embeddingStatement.executeUpdate(chunkEmbeddingInsert(
                        UUID.randomUUID(), chunkId, generationId, "[1,2,3]")))
                        .isInstanceOf(SQLException.class)
                        .satisfies(error -> assertThat(((SQLException) error).getSQLState())
                                .isEqualTo("55P03"));

                embeddingConnection.rollback();
                dimensionConnection.commit();
            }
        }

        assertEmbeddingDimensionsMatchGeneration(generationId, 4, 0);
    }

    @Test
    void ordinaryEmbeddingWritesForSameGenerationKeepSharedConcurrency() throws Exception {
        try (var context = startMigrationApplication()) {
            assertThat(context.isActive()).isTrue();
        }

        UUID firstChunkId = insertChunk();
        UUID secondChunkId = insertChunk();
        UUID generationId = UUID.randomUUID();
        insertIndexGeneration(generationId, 3);

        try (var firstConnection = openPostgresConnection();
                var secondConnection = openPostgresConnection()) {
            firstConnection.setAutoCommit(false);
            secondConnection.setAutoCommit(false);

            try (var firstStatement = firstConnection.createStatement();
                    var secondStatement = secondConnection.createStatement()) {
                firstStatement.executeUpdate(chunkEmbeddingInsert(
                        UUID.randomUUID(), firstChunkId, generationId, "[1,2,3]"));
                secondStatement.execute("SET LOCAL lock_timeout = '250ms'");
                assertThat(secondStatement.executeUpdate(chunkEmbeddingInsert(
                        UUID.randomUUID(), secondChunkId, generationId, "[4,5,6]")))
                        .isEqualTo(1);

                secondConnection.commit();
                firstConnection.commit();
            }
        }

        assertEmbeddingDimensionsMatchGeneration(generationId, 3, 2);
    }

    private static void assertDatabaseIsEmpty() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM information_schema.tables
                        WHERE table_schema = 'public'
                          AND table_type = 'BASE TABLE'
                        """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getInt(1)).isZero();
            assertThat(result.next()).isFalse();
        }
    }

    private static void assertPostgresMajorVersion(int expectedMajorVersion) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("SHOW server_version_num")) {
            assertThat(result.next()).isTrue();
            assertThat(result.getInt(1) / 10_000).isEqualTo(expectedMajorVersion);
            assertThat(result.next()).isFalse();
        }
    }

    private static void assertExtensionExists(String extensionName, String expectedVersion)
            throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT extversion
                        FROM pg_extension
                        WHERE extname = ?
                        """)) {
            statement.setString(1, extensionName);

            try (var result = statement.executeQuery()) {
                assertThat(result.next())
                        .as("Expected extension %s", extensionName)
                        .isTrue();
                assertThat(result.getString("extversion")).isEqualTo(expectedVersion);
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertSuccessfulFlywayVersion(String version) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT success
                        FROM flyway_schema_history
                        WHERE version = ?
                        """)) {
            statement.setString(1, version);

            try (var result = statement.executeQuery()) {
                assertThat(result.next())
                        .as("Expected Flyway version %s", version)
                        .isTrue();
                assertThat(result.getBoolean("success")).isTrue();
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertNoFailedFlywayMigration() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT COUNT(*) AS failed_count
                        FROM flyway_schema_history
                        WHERE success = false
                        """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getInt("failed_count")).isZero();
        }
    }

    private static void assertDomainTablesExist() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT table_name
                        FROM information_schema.tables
                        WHERE table_schema = 'public'
                          AND table_type = 'BASE TABLE'
                          AND table_name <> 'flyway_schema_history'
                        ORDER BY table_name
                        """)) {
            var actual = new ArrayList<String>();
            while (result.next()) {
                actual.add(result.getString("table_name"));
            }
            assertThat(actual).containsExactly(
                    "activity_source_references",
                    "ai_request_records",
                    "chunk_embeddings",
                    "chunk_text_block_links",
                    "chunk_visual_links",
                    "chunks",
                    "document_nodes",
                    "evidence_events",
                    "figure_interpretation_approvals",
                    "generated_artifact_sources",
                    "generated_artifacts",
                    "index_generations",
                    "learning_activities",
                    "learning_evidence",
                    "learning_objectives",
                    "material_topic_links",
                    "material_versions",
                    "materials",
                    "misconception_evidence",
                    "mission_materials",
                    "processing_jobs",
                    "provider_usage_records",
                    "reflection_evidence",
                    "review_evidence_links",
                    "review_records",
                    "source_references",
                    "spring_session",
                    "spring_session_attributes",
                    "student_attempts",
                    "study_missions",
                    "subjects",
                    "subtopics",
                    "text_blocks",
                    "topics",
                    "user_password_credentials",
                    "users",
                    "visual_assets");
        }
    }

    private static void assertLearningActivityCompatibilityColumns() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT column_name, is_nullable
                        FROM information_schema.columns
                        WHERE table_schema = 'public'
                          AND table_name = 'learning_activities'
                          AND column_name IN (
                              'represented_action_type', 'question_intent', 'template_signature')
                        ORDER BY column_name
                        """)) {
            Map<String, String> actual = new java.util.LinkedHashMap<>();
            while (result.next()) {
                actual.put(result.getString("column_name"), result.getString("is_nullable"));
            }
            assertThat(actual).containsExactly(
                    Map.entry("question_intent", "YES"),
                    Map.entry("represented_action_type", "NO"),
                    Map.entry("template_signature", "YES"));
        }
    }

    private static void assertLearningEvidenceSchema() throws SQLException {
        assertColumnsMatch("evidence_events", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("user_id", "uuid:NO"),
                Map.entry("topic_id", "uuid:NO"),
                Map.entry("subtopic_id", "uuid:YES"),
                Map.entry("concept_key", "character varying:YES"),
                Map.entry("student_attempt_id", "uuid:YES"),
                Map.entry("learning_activity_id", "uuid:NO"),
                Map.entry("event_type", "character varying:NO"),
                Map.entry("outcome", "character varying:NO"),
                Map.entry("difficulty", "character varying:YES"),
                Map.entry("confidence", "character varying:YES"),
                Map.entry("occurred_at", "timestamp with time zone:NO"),
                Map.entry("created_at", "timestamp with time zone:NO")));
        assertColumnsMatch("learning_evidence", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("user_id", "uuid:NO"),
                Map.entry("topic_id", "uuid:NO"),
                Map.entry("subtopic_id", "uuid:YES"),
                Map.entry("concept_key", "character varying:YES"),
                Map.entry("evidence_dimension", "character varying:NO"),
                Map.entry("state", "character varying:NO"),
                Map.entry("supporting_event_count", "integer:NO"),
                Map.entry("last_observed_at", "timestamp with time zone:YES"),
                Map.entry("updated_at", "timestamp with time zone:NO")));
        assertNamedConstraint("evidence_events", "pk_evidence_events", "PRIMARY KEY (id)", null);
        assertNamedConstraint("evidence_events", "fk_evidence_events_user",
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("evidence_events", "fk_evidence_events_topic",
                "FOREIGN KEY (topic_id) REFERENCES topics(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("evidence_events", "fk_evidence_events_subtopic_same_topic",
                "FOREIGN KEY (subtopic_id, topic_id) REFERENCES subtopics(id, topic_id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("evidence_events", "fk_evidence_events_student_attempt",
                "FOREIGN KEY (student_attempt_id) REFERENCES student_attempts(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("evidence_events", "fk_evidence_events_learning_activity",
                "FOREIGN KEY (learning_activity_id) REFERENCES learning_activities(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("learning_evidence", "pk_learning_evidence", "PRIMARY KEY (id)", null);
        assertNamedConstraint("learning_evidence", "fk_learning_evidence_user",
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("learning_evidence", "fk_learning_evidence_topic",
                "FOREIGN KEY (topic_id) REFERENCES topics(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("learning_evidence", "fk_learning_evidence_subtopic_same_topic",
                "FOREIGN KEY (subtopic_id, topic_id) REFERENCES subtopics(id, topic_id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("learning_evidence", "uq_learning_evidence_projection_key",
                "UNIQUE NULLS NOT DISTINCT (user_id, topic_id, subtopic_id, concept_key, evidence_dimension)", null);
        assertCheckConstraintContains("learning_evidence", "chk_learning_evidence_dimension",
                "RETRIEVAL", "UNDERSTANDING", "CONNECTION", "APPLICATION",
                "VISUAL_IDENTIFICATION", "REVIEW_RETENTION");
        assertCheckConstraintContains("learning_evidence", "chk_learning_evidence_state",
                "STRONG", "DEVELOPING", "WEAK", "INSUFFICIENT_EVIDENCE");
        assertCheckConstraintContains("learning_evidence", "chk_learning_evidence_supporting_event_count",
                "supporting_event_count", ">= 0");
        assertColumnDefault("learning_evidence", "supporting_event_count", "0");
        assertIndex("evidence_events", "idx_evidence_events_user_topic_occurred_at", false,
                "user_id", "topic_id", "occurred_at");
        assertIndex("learning_evidence", "idx_learning_evidence_user_topic_dimension", false,
                "user_id", "topic_id", "evidence_dimension");
        assertNamedConstraint("evidence_events", "uq_evidence_events_id_user_topic",
                "UNIQUE (id, user_id, topic_id)", null);
        assertConstraintCount("evidence_events", "UNIQUE", 1);
        assertNoCheckConstraints("evidence_events");
    }

    private static void assertContextualEvidenceSchema() throws SQLException {
        String misconception = "misconception_evidence";
        assertColumnsMatch(misconception, Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("user_id", "uuid:NO"),
                Map.entry("topic_id", "uuid:NO"),
                Map.entry("concept_key", "character varying:YES"),
                Map.entry("description", "text:NO"),
                Map.entry("status", "character varying:NO"),
                Map.entry("first_observed_event_id", "uuid:NO"),
                Map.entry("last_observed_event_id", "uuid:NO"),
                Map.entry("first_observed_at", "timestamp with time zone:NO"),
                Map.entry("last_observed_at", "timestamp with time zone:NO"),
                Map.entry("resolved_at", "timestamp with time zone:YES"),
                Map.entry("created_at", "timestamp with time zone:NO"),
                Map.entry("updated_at", "timestamp with time zone:NO")));
        assertColumnDefaultsMatch(misconception, Map.of("status", "'POSSIBLE'::character varying"));
        assertNamedConstraint(misconception, "pk_misconception_evidence", "PRIMARY KEY (id)", null);
        assertNamedConstraint(misconception, "fk_misconception_evidence_user",
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(misconception, "fk_misconception_evidence_topic",
                "FOREIGN KEY (topic_id) REFERENCES topics(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(misconception, "fk_misconception_evidence_first_event",
                "FOREIGN KEY (first_observed_event_id, user_id, topic_id) "
                        + "REFERENCES evidence_events(id, user_id, topic_id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(misconception, "fk_misconception_evidence_last_event",
                "FOREIGN KEY (last_observed_event_id, user_id, topic_id) "
                        + "REFERENCES evidence_events(id, user_id, topic_id) ON DELETE RESTRICT", "r");
        assertConstraintCount(misconception, "FOREIGN KEY", 4);
        assertCheckConstraintContains(misconception, "chk_misconception_evidence_status",
                "'POSSIBLE'", "'ACTIVE'", "'RESOLVED'");
        assertNamedConstraint(misconception, "chk_misconception_evidence_observation_order",
                "CHECK ((first_observed_at <= last_observed_at))", null);
        assertIndex(misconception, "idx_misconception_evidence_user_topic_status", false,
                "(user_id, topic_id, status)");
        assertNoConstraintType(misconception, "UNIQUE");

        String reflection = "reflection_evidence";
        assertColumnsMatch(reflection, Map.of(
                "id", "uuid:NO",
                "user_id", "uuid:NO",
                "study_mission_id", "uuid:NO",
                "learning_activity_id", "uuid:YES",
                "confidence", "character varying:YES",
                "remaining_confusion", "text:YES",
                "interpreted_concepts", "jsonb:YES",
                "created_at", "timestamp with time zone:NO"));
        assertColumnDefaultsMatch(reflection, Map.of());
        assertNamedConstraint("study_missions", "uq_study_missions_id_user",
                "UNIQUE (id, user_id)", null);
        assertNamedConstraint("learning_activities", "uq_learning_activities_id_mission",
                "UNIQUE (id, study_mission_id)", null);
        assertNamedConstraint(reflection, "pk_reflection_evidence", "PRIMARY KEY (id)", null);
        assertNamedConstraint(reflection, "fk_reflection_evidence_user",
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(reflection, "fk_reflection_evidence_mission",
                "FOREIGN KEY (study_mission_id, user_id) "
                        + "REFERENCES study_missions(id, user_id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(reflection, "fk_reflection_evidence_activity",
                "FOREIGN KEY (learning_activity_id, study_mission_id) "
                        + "REFERENCES learning_activities(id, study_mission_id) ON DELETE RESTRICT", "r");
        assertConstraintCount(reflection, "FOREIGN KEY", 3);
        assertIndex(reflection, "idx_reflection_evidence_user_mission", false,
                "(user_id, study_mission_id)");
        assertNoConstraintType(reflection, "UNIQUE");
        assertNoCheckConstraints(reflection);
    }

    private static void assertReviewSchema() throws SQLException {
        String reviews = "review_records";
        assertColumnsMatch(reviews, Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("user_id", "uuid:NO"),
                Map.entry("topic_id", "uuid:NO"),
                Map.entry("subtopic_id", "uuid:YES"),
                Map.entry("concept_key", "character varying:YES"),
                Map.entry("status", "character varying:NO"),
                Map.entry("priority", "character varying:NO"),
                Map.entry("reason_code", "character varying:NO"),
                Map.entry("eligible_at", "timestamp with time zone:NO"),
                Map.entry("scheduled_at", "timestamp with time zone:YES"),
                Map.entry("completed_at", "timestamp with time zone:YES"),
                Map.entry("created_at", "timestamp with time zone:NO"),
                Map.entry("updated_at", "timestamp with time zone:NO")));
        assertColumnDefaultsMatch(reviews, Map.of());
        assertNamedConstraint(reviews, "pk_review_records", "PRIMARY KEY (id)", null);
        assertNamedConstraint(reviews, "uq_review_records_id_user_topic", "UNIQUE (id, user_id, topic_id)", null);
        assertNamedConstraint(reviews, "fk_review_records_user",
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(reviews, "fk_review_records_topic",
                "FOREIGN KEY (topic_id) REFERENCES topics(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(reviews, "fk_review_records_subtopic_same_topic",
                "FOREIGN KEY (subtopic_id, topic_id) REFERENCES subtopics(id, topic_id) ON DELETE RESTRICT", "r");
        assertConstraintCount(reviews, "FOREIGN KEY", 3);
        assertCheckConstraintContains(reviews, "chk_review_records_status",
                "'PENDING'", "'AVAILABLE'", "'IN_PROGRESS'", "'COMPLETED'", "'CANCELLED'");
        assertCheckConstraintContains(reviews, "chk_review_records_priority", "'HIGH'", "'MEDIUM'", "'LOW'");
        assertCheckConstraintContains(reviews, "chk_review_records_reason_code", "~", "[^[:space:]]");
        assertIndex(reviews, "idx_review_records_user_status_eligible_at", false, "(user_id, status, eligible_at)");

        String links = "review_evidence_links";
        assertColumnsMatch(links, Map.of(
                "review_record_id", "uuid:NO",
                "evidence_event_id", "uuid:NO",
                "user_id", "uuid:NO",
                "topic_id", "uuid:NO"));
        assertColumnDefaultsMatch(links, Map.of());
        assertNamedConstraint(links, "pk_review_evidence_links",
                "PRIMARY KEY (review_record_id, evidence_event_id)", null);
        assertNamedConstraint(links, "fk_review_evidence_links_review",
                "FOREIGN KEY (review_record_id, user_id, topic_id) "
                        + "REFERENCES review_records(id, user_id, topic_id) ON DELETE RESTRICT", "r");
        assertNamedConstraint(links, "fk_review_evidence_links_event",
                "FOREIGN KEY (evidence_event_id, user_id, topic_id) "
                        + "REFERENCES evidence_events(id, user_id, topic_id) ON DELETE RESTRICT", "r");
        assertConstraintCount(links, "FOREIGN KEY", 2);
        assertIndex(links, "idx_review_evidence_links_evidence_event_id", false, "(evidence_event_id)");

        assertNamedConstraint("study_missions", "uq_study_missions_review_record", "UNIQUE (review_record_id)", null);
        assertNamedConstraint("study_missions", "fk_study_missions_review_record",
                "FOREIGN KEY (review_record_id, user_id, topic_id) "
                        + "REFERENCES review_records(id, user_id, topic_id) ON DELETE RESTRICT", "r");
    }

    private static void assertColumnDefaultsMatch(String table, Map<String, String> expected) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT column_name, column_default
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = ? AND column_default IS NOT NULL
                        """)) {
            statement.setString(1, table);
            try (var rows = statement.executeQuery()) {
                var actual = new java.util.HashMap<String, String>();
                while (rows.next()) {
                    actual.put(rows.getString("column_name"), rows.getString("column_default"));
                }
                assertThat(actual).containsExactlyInAnyOrderEntriesOf(expected);
            }
        }
    }

    private static void assertAiDiagnosticsSchema() throws SQLException {
        assertColumnsMatch("ai_request_records", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("user_id", "uuid:YES"),
                Map.entry("task_type", "character varying:NO"),
                Map.entry("prompt_id", "character varying:NO"),
                Map.entry("prompt_version", "character varying:NO"),
                Map.entry("provider", "character varying:NO"),
                Map.entry("model", "character varying:NO"),
                Map.entry("status", "character varying:NO"),
                Map.entry("grounding_mode", "character varying:YES"),
                Map.entry("input_token_count", "integer:YES"),
                Map.entry("output_token_count", "integer:YES"),
                Map.entry("latency_ms", "bigint:YES"),
                Map.entry("retry_count", "integer:NO"),
                Map.entry("error_code", "character varying:YES"),
                Map.entry("created_at", "timestamp with time zone:NO")));
        assertColumnsMatch("provider_usage_records", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("provider", "character varying:NO"),
                Map.entry("model", "character varying:NO"),
                Map.entry("user_id", "uuid:YES"),
                Map.entry("task_type", "character varying:NO"),
                Map.entry("request_count", "integer:NO"),
                Map.entry("input_tokens", "bigint:YES"),
                Map.entry("output_tokens", "bigint:YES"),
                Map.entry("estimated_cost", "numeric:YES"),
                Map.entry("occurred_at", "timestamp with time zone:NO")));
        assertForeignKey("ai_request_records", "user_id", "users", "id", "SET NULL");
        assertForeignKey("provider_usage_records", "user_id", "users", "id", "SET NULL");
        assertIndex("ai_request_records", "idx_ai_request_records_provider_created_at", false,
                "provider", "created_at");
        assertColumnDefault("ai_request_records", "retry_count", "0");
        assertColumnDefault("provider_usage_records", "request_count", "1");
    }

    private static void assertDocumentStructureSchema() throws SQLException {
        assertColumnsMatch("document_nodes", Map.ofEntries(
                Map.entry("id", "uuid:NO"), Map.entry("material_version_id", "uuid:NO"),
                Map.entry("parent_id", "uuid:YES"), Map.entry("node_type", "character varying:NO"),
                Map.entry("title", "character varying:YES"), Map.entry("ordinal", "integer:YES"),
                Map.entry("start_page", "integer:YES"), Map.entry("end_page", "integer:YES"),
                Map.entry("start_offset", "bigint:YES"), Map.entry("end_offset", "bigint:YES"),
                Map.entry("detection_origin", "character varying:NO"),
                Map.entry("detection_confidence", "character varying:YES"),
                Map.entry("created_at", "timestamp with time zone:NO")));
        assertColumnsMatch("text_blocks", Map.ofEntries(
                Map.entry("id", "uuid:NO"), Map.entry("material_version_id", "uuid:NO"),
                Map.entry("document_node_id", "uuid:YES"), Map.entry("page_number", "integer:YES"),
                Map.entry("block_type", "character varying:NO"), Map.entry("ordinal", "integer:NO"),
                Map.entry("content", "text:NO"), Map.entry("normalized_content", "text:YES"), Map.entry("extraction_method", "character varying:NO"),
                Map.entry("quality", "character varying:YES"),
                Map.entry("created_at", "timestamp with time zone:NO")));
        assertNamedConstraint("document_nodes", "uq_document_nodes_id_material_version",
                "UNIQUE (id, material_version_id)", null);
        assertNamedConstraint("document_nodes", "fk_document_nodes_material_version",
                "FOREIGN KEY (material_version_id) REFERENCES material_versions(id) ON DELETE CASCADE", "c");
        assertNamedConstraint("document_nodes", "fk_document_nodes_parent_same_version",
                "FOREIGN KEY (parent_id, material_version_id) REFERENCES document_nodes(id, material_version_id) DEFERRABLE INITIALLY DEFERRED", "a");
        assertNamedConstraint("text_blocks", "fk_text_blocks_material_version",
                "FOREIGN KEY (material_version_id) REFERENCES material_versions(id) ON DELETE CASCADE", "c");
        assertNamedConstraint("text_blocks", "fk_text_blocks_node_same_version",
                "FOREIGN KEY (document_node_id, material_version_id) REFERENCES document_nodes(id, material_version_id) DEFERRABLE INITIALLY DEFERRED", "a");
        assertNamedConstraint("text_blocks", "uq_text_blocks_material_version_ordinal",
                "UNIQUE (material_version_id, ordinal)", null);
        assertIndex("document_nodes", "uq_document_nodes_document_root", true,
                "material_version_id", "DOCUMENT", "parent_id", "IS NULL");
        assertIndex("document_nodes", "uq_document_nodes_sibling_ordinal", true,
                "material_version_id", "parent_id", "ordinal", "NULLS NOT DISTINCT", "ordinal IS NOT NULL");
        assertIndex("text_blocks", "idx_text_blocks_material_version_page", false,
                "material_version_id", "page_number");
        assertCheckConstraintContains("document_nodes", "chk_document_nodes_node_type",
                "DOCUMENT", "CHAPTER", "SECTION", "SUBSECTION", "HEADING", "PAGE_GROUP",
                "TRANSCRIPT_SEGMENT_GROUP");
        assertCheckConstraintContains("document_nodes", "chk_document_nodes_detection_origin",
                "NATIVE", "HEURISTIC", "AI_ASSISTED", "USER_CONFIRMED");
        assertCheckConstraintContains("text_blocks", "chk_text_blocks_block_type",
                "PAGE_TEXT", "HEADING", "PARAGRAPH", "LIST", "CAPTION", "TABLE_TEXT", "TRANSCRIPT");
        assertCheckConstraintContains("text_blocks", "chk_text_blocks_extraction_method", "NATIVE", "OCR");
        assertCheckConstraintContains("text_blocks", "chk_text_blocks_quality", "STRONG", "LIMITED", "POOR");
    }

    private static org.springframework.context.ConfigurableApplicationContext startMigrationApplication() {
        String executable = java.nio.file.Path.of(
                System.getProperty("java.home"), "bin",
                System.getProperty("os.name", "").startsWith("Windows") ? "java.exe" : "java")
                .toAbsolutePath().normalize().toString();
        return startApplicationWithFlywayAndArguments(
                new Class<?>[0], "--hippocampus.materials.processing.pdf.ocr-executable=" + executable);
    }

    private static org.springframework.context.ConfigurableApplicationContext startMigrationApplicationAtTarget(
            String target) {
        return startApplicationWithFlywayAndArguments(
                new Class<?>[0],
                "--spring.flyway.target=" + target,
                "--spring.jpa.hibernate.ddl-auto=none");
    }

    private static UUID insertLegacyLearningActivity(String activityType) throws SQLException {
        return insertMigrationActivity(activityType, false).activityId();
    }

    private record MigrationActivity(UUID userId, UUID subjectId, UUID topicId,
            UUID missionId, UUID activityId) {
    }

    private static MigrationActivity insertMigrationActivity(String activityType, boolean withRepresentedAction)
            throws SQLException {
        return insertMigrationActivity(activityType, withRepresentedAction, "now()");
    }

    private static MigrationActivity insertMigrationActivity(
            String activityType, boolean withRepresentedAction, String timestamp) throws SQLException {
        UUID userId = UUID.randomUUID();
        UUID subjectId = UUID.randomUUID();
        UUID topicId = UUID.randomUUID();
        UUID missionId = UUID.randomUUID();
        UUID objectiveId = UUID.randomUUID();
        UUID activityId = UUID.randomUUID();
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO users (id, email, status, created_at, updated_at)
                    VALUES ('%s', '%s@example.test', 'ACTIVE', %s, %s)
                    """.formatted(userId, userId, timestamp, timestamp));
            statement.executeUpdate("""
                    INSERT INTO subjects (id, user_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Migration subject', 'ACTIVE', %s, %s)
                    """.formatted(subjectId, userId, timestamp, timestamp));
            statement.executeUpdate("""
                    INSERT INTO topics (id, subject_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Migration topic', 'ACTIVE', %s, %s)
                    """.formatted(topicId, subjectId, timestamp, timestamp));
            statement.executeUpdate("""
                    INSERT INTO study_missions (
                        id, user_id, topic_id, status, grounding_mode, created_at, updated_at)
                    VALUES ('%s', '%s', '%s', 'ACTIVE', 'STRICT_SOURCE', %s, %s)
                    """.formatted(missionId, userId, topicId, timestamp, timestamp));
            statement.executeUpdate("""
                    INSERT INTO learning_objectives (
                        id, study_mission_id, objective_text, status, created_at)
                    VALUES ('%s', '%s', 'Migration objective', 'ACTIVE', %s)
                    """.formatted(objectiveId, missionId, timestamp));
            statement.executeUpdate("""
                    INSERT INTO learning_activities (
                        id, study_mission_id, learning_objective_id, activity_type,
                        status, sequence_number, source_required, created_at%s)
                    VALUES ('%s', '%s', '%s', '%s', 'COMPLETED', 1, false, %s%s)
                    """.formatted(withRepresentedAction ? ", represented_action_type" : "",
                    activityId, missionId, objectiveId, activityType, timestamp,
                    withRepresentedAction ? ", 'RETRIEVE'" : ""));
        }
        return new MigrationActivity(userId, subjectId, topicId, missionId, activityId);
    }

    private static String evidenceEventInsert(
            UUID id, UUID userId, UUID topicId, UUID subtopicId,
            UUID studentAttemptId, UUID learningActivityId) {
        String attemptValue = studentAttemptId == null ? "NULL" : "'" + studentAttemptId + "'";
        String subtopicValue = subtopicId == null ? "NULL" : "'" + subtopicId + "'";
        return """
                INSERT INTO evidence_events (
                    id, user_id, topic_id, subtopic_id, student_attempt_id,
                    learning_activity_id, event_type, outcome, occurred_at, created_at)
                VALUES ('%s', '%s', '%s', %s, %s, '%s',
                        'RETRIEVAL_ATTEMPT', 'CORRECT', now(), now())
                """.formatted(
                id, userId, topicId, subtopicValue, attemptValue, learningActivityId);
    }

    private static String learningEvidenceInsert(
            UUID id, UUID userId, UUID topicId, UUID subtopicId,
            String evidenceDimension, String state, Integer supportingEventCount) {
        if (supportingEventCount == null) {
            return """
                    INSERT INTO learning_evidence (
                        id, user_id, topic_id, subtopic_id, evidence_dimension, state, updated_at)
                    VALUES ('%s', '%s', '%s', '%s', '%s', '%s', now())
                    """.formatted(id, userId, topicId, subtopicId, evidenceDimension, state);
        }
        return """
                INSERT INTO learning_evidence (
                    id, user_id, topic_id, subtopic_id, evidence_dimension, state,
                    supporting_event_count, updated_at)
                VALUES ('%s', '%s', '%s', '%s', '%s', '%s', %d, now())
                """.formatted(
                id, userId, topicId, subtopicId, evidenceDimension, state, supportingEventCount);
    }

    private static String learningActivityColumn(UUID activityId, String column) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement(
                        "SELECT " + column + " FROM learning_activities WHERE id = ?")) {
            statement.setObject(1, activityId);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                String value = result.getString(1);
                assertThat(result.next()).isFalse();
                return value;
            }
        }
    }

    private static void assertVisualAssetSchema() throws SQLException {
        assertColumnsMatch("visual_assets", Map.ofEntries(
                Map.entry("id", "uuid:NO"), Map.entry("material_version_id", "uuid:NO"),
                Map.entry("document_node_id", "uuid:YES"), Map.entry("page_number", "integer:NO"),
                Map.entry("storage_key", "character varying:NO"),
                Map.entry("visual_type", "character varying:NO"), Map.entry("caption", "text:YES"),
                Map.entry("nearby_text", "text:YES"),
                Map.entry("interpretation_status", "character varying:NO"),
                Map.entry("width_px", "integer:YES"), Map.entry("height_px", "integer:YES"),
                Map.entry("content_hash", "character varying:NO"),
                Map.entry("created_at", "timestamp with time zone:NO")));
        assertNamedConstraint("visual_assets", "fk_visual_assets_material_version",
                "FOREIGN KEY (material_version_id) REFERENCES material_versions(id) ON DELETE CASCADE", "c");
        assertNamedConstraint("visual_assets", "fk_visual_assets_node_same_version",
                "FOREIGN KEY (document_node_id, material_version_id) REFERENCES document_nodes(id, material_version_id) DEFERRABLE INITIALLY DEFERRED", "a");
        assertNamedConstraint("visual_assets", "uq_visual_assets_page_content",
                "UNIQUE (material_version_id, page_number, content_hash)", null);
        assertNamedConstraint("visual_assets", "uq_visual_assets_storage_key", "UNIQUE (storage_key)", null);
        assertIndex("visual_assets", "idx_visual_assets_material_version_page", false,
                "material_version_id", "page_number");
        assertCheckConstraintContains("visual_assets", "chk_visual_assets_visual_type",
                "ANATOMY_DIAGRAM", "HISTOLOGY", "PATHOLOGY", "RADIOLOGY", "FLOW_DIAGRAM",
                "TABLE", "CHART", "SLIDE_FIGURE", "OTHER");
        assertCheckConstraintContains("visual_assets", "chk_visual_assets_interpretation_status",
                "UNASSESSED", "SUPPORTED", "LIMITED", "UNSUPPORTED", "FAILED");
        assertCheckConstraintContains("visual_assets", "chk_visual_assets_page_number", "page_number", ">= 1");
        assertCheckConstraintContains("visual_assets", "chk_visual_assets_width", "width_px", ">= 1");
        assertCheckConstraintContains("visual_assets", "chk_visual_assets_height", "height_px", ">= 1");
    }

    private static void assertChunkSchema() throws SQLException {
        assertColumnsMatch("chunks", Map.ofEntries(
                Map.entry("id", "uuid:NO"), Map.entry("material_version_id", "uuid:NO"),
                Map.entry("document_node_id", "uuid:YES"), Map.entry("chunk_index", "integer:NO"),
                Map.entry("content", "text:NO"), Map.entry("token_count", "integer:YES"),
                Map.entry("page_start", "integer:YES"), Map.entry("page_end", "integer:YES"),
                Map.entry("timestamp_start_ms", "bigint:YES"), Map.entry("timestamp_end_ms", "bigint:YES"),
                Map.entry("heading_path", "jsonb:YES"), Map.entry("content_type", "character varying:NO"),
                Map.entry("extraction_method", "character varying:NO"), Map.entry("quality", "character varying:YES"),
                Map.entry("source_order", "bigint:YES"), Map.entry("is_active", "boolean:NO"),
                Map.entry("created_at", "timestamp with time zone:NO")));
        assertColumnsMatch("chunk_text_block_links", Map.of(
                "chunk_id", "uuid:NO", "text_block_id", "uuid:NO", "material_version_id", "uuid:NO",
                "source_position", "integer:NO", "is_overlap", "boolean:NO"));
        assertColumnsMatch("chunk_visual_links", Map.of(
                "chunk_id", "uuid:NO", "visual_asset_id", "uuid:NO",
                "material_version_id", "uuid:NO", "relationship_type", "character varying:NO"));
        assertNamedConstraint("chunks", "uq_chunks_material_version_index",
                "UNIQUE (material_version_id, chunk_index)", null);
        assertNamedConstraint("chunks", "uq_chunks_id_material_version",
                "UNIQUE (id, material_version_id)", null);
        assertNamedConstraint("text_blocks", "uq_text_blocks_id_material_version",
                "UNIQUE (id, material_version_id)", null);
        assertNamedConstraint("chunk_text_block_links", "pk_chunk_text_block_links",
                "PRIMARY KEY (chunk_id, source_position)", null);
        assertIndex("chunk_text_block_links", "idx_chunk_text_block_links_text_block", false,
                "text_block_id", "material_version_id");
        assertIndex("chunks", "idx_chunks_active_content_fts", false,
                "USING gin", "to_tsvector('simple'::regconfig, content)", "WHERE (is_active = true)");
        assertIndex("chunks", "idx_chunks_active_content_trgm", false,
                "USING gin", "content gin_trgm_ops", "WHERE (is_active = true)");
        assertCheckConstraintContains("chunks", "chk_chunks_content_type", "TEXT", "TABLE");
        assertCheckConstraintContains("chunks", "chk_chunks_extraction_method", "NATIVE", "OCR");
        assertCheckConstraintContains("chunk_text_block_links", "chk_chunk_text_block_links_position",
                "source_position", ">= 1");
    }

    private static void assertEmbeddingSchema() throws SQLException {
        assertColumnsMatch("index_generations", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("embedding_provider", "character varying:NO"),
                Map.entry("embedding_model", "character varying:NO"),
                Map.entry("embedding_model_version", "character varying:YES"),
                Map.entry("embedding_dimension", "integer:NO"),
                Map.entry("chunking_version", "character varying:NO"),
                Map.entry("status", "character varying:NO"),
                Map.entry("created_at", "timestamp with time zone:NO"),
                Map.entry("activated_at", "timestamp with time zone:YES")));
        assertColumnsMatch("chunk_embeddings", Map.of(
                "id", "uuid:NO", "chunk_id", "uuid:NO", "index_generation_id", "uuid:NO",
                "embedding", "USER-DEFINED:NO", "created_at", "timestamp with time zone:NO"));
        assertGenericVectorColumn();

        assertNamedConstraint("index_generations", "pk_index_generations", "PRIMARY KEY (id)", null);
        assertNamedConstraint("index_generations", "chk_index_generations_embedding_dimension",
                "CHECK ((embedding_dimension > 0))", null);
        assertCheckConstraintContains("index_generations", "chk_index_generations_status",
                "BUILDING", "ACTIVE", "INACTIVE", "FAILED");
        assertNamedConstraint("chunk_embeddings", "pk_chunk_embeddings", "PRIMARY KEY (id)", null);
        assertNamedConstraint("chunk_embeddings", "fk_chunk_embeddings_chunk",
                "FOREIGN KEY (chunk_id) REFERENCES chunks(id) ON DELETE CASCADE", "c");
        assertNamedConstraint("chunk_embeddings", "fk_chunk_embeddings_index_generation",
                "FOREIGN KEY (index_generation_id) REFERENCES index_generations(id)", "a");
        assertNamedConstraint("chunk_embeddings", "uq_chunk_embeddings_chunk_generation",
                "UNIQUE (chunk_id, index_generation_id)", null);
        assertConstraintColumns("chunk_embeddings", "UNIQUE", List.of("chunk_id", "index_generation_id"));
        assertNoConstraintType("index_generations", "UNIQUE");
        assertTriggerExists("chunk_embeddings", "trg_chunk_embeddings_dimension");
        assertTriggerExists("index_generations", "trg_index_generations_dimension_change");
    }

    private static void assertGenericVectorColumn() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT format_type(attribute.atttypid, attribute.atttypmod) AS formatted_type,
                               attribute.atttypmod
                          FROM pg_attribute attribute
                         WHERE attribute.attrelid = 'public.chunk_embeddings'::regclass
                           AND attribute.attname = 'embedding'
                           AND NOT attribute.attisdropped
                        """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString("formatted_type")).isEqualTo("vector");
            assertThat(result.getInt("atttypmod")).isEqualTo(-1);
            assertThat(result.next()).isFalse();
        }
    }

    private static void assertNoConstraintType(String tableName, String constraintType)
            throws SQLException {
        assertConstraintCount(tableName, constraintType, 0);
    }

    private static void assertConstraintCount(String tableName, String constraintType, int expected)
            throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                          FROM information_schema.table_constraints
                         WHERE table_schema = 'public'
                           AND table_name = ?
                           AND constraint_type = ?
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, constraintType);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isEqualTo(expected);
            }
        }
    }

    private static void assertNoCheckConstraints(String tableName) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                        FROM pg_constraint
                        WHERE conrelid = ('public.' || ?)::regclass
                          AND contype = 'c'
                        """)) {
            statement.setString(1, tableName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isZero();
            }
        }
    }

    private static void assertTriggerExists(String tableName, String triggerName) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT COUNT(*)
                          FROM information_schema.triggers
                         WHERE event_object_schema = 'public'
                           AND event_object_table = ?
                           AND trigger_name = ?
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, triggerName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt(1)).isPositive();
            }
        }
    }

    private static UUID insertChunk() throws SQLException {
        UUID userId = UUID.randomUUID();
        UUID materialId = UUID.randomUUID();
        UUID materialVersionId = UUID.randomUUID();
        UUID chunkId = UUID.randomUUID();
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO users (id, email, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'ACTIVE', now(), now())
                    """.formatted(userId, "embedding-test-" + userId + "@example.test"));
            statement.executeUpdate("""
                    INSERT INTO materials (id, user_id, title, material_type, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Embedding test', 'PDF', 'ACTIVE', now(), now())
                    """.formatted(materialId, userId));
            statement.executeUpdate("""
                    INSERT INTO material_versions
                        (id, material_id, version_number, processing_status, created_at)
                    VALUES ('%s', '%s', 1, 'COMPLETE', now())
                    """.formatted(materialVersionId, materialId));
            statement.executeUpdate("""
                    INSERT INTO chunks
                        (id, material_version_id, chunk_index, content, content_type,
                         extraction_method, is_active, created_at)
                    VALUES ('%s', '%s', 1, 'Dimension test chunk', 'TEXT', 'NATIVE', true, now())
                    """.formatted(chunkId, materialVersionId));
        }
        return chunkId;
    }

    private static String indexGenerationInsert(UUID id, int dimension, String status) {
        return """
                INSERT INTO index_generations
                    (id, embedding_provider, embedding_model, embedding_model_version,
                     embedding_dimension, chunking_version, status, created_at)
                VALUES ('%s', 'test-provider', 'test-model', NULL, %d, 'CHUNKER_V1', '%s', now())
                """.formatted(id, dimension, status);
    }

    private static String chunkEmbeddingInsert(
            UUID id, UUID chunkId, UUID generationId, String embedding) {
        return """
                INSERT INTO chunk_embeddings
                    (id, chunk_id, index_generation_id, embedding, created_at)
                VALUES ('%s', '%s', '%s', '%s'::vector, now())
                """.formatted(id, chunkId, generationId, embedding);
    }

    private static void insertIndexGeneration(UUID generationId, int dimension) throws SQLException {
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate(indexGenerationInsert(generationId, dimension, "BUILDING"));
        }
    }

    private static void assertEmbeddingDimensionsMatchGeneration(
            UUID generationId, int expectedDimension, int expectedEmbeddingCount) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT generation.embedding_dimension,
                               count(embedding.id) AS embedding_count,
                               count(embedding.id) FILTER (
                                   WHERE vector_dims(embedding.embedding) <> generation.embedding_dimension
                               ) AS mismatch_count
                          FROM index_generations generation
                          LEFT JOIN chunk_embeddings embedding
                            ON embedding.index_generation_id = generation.id
                         WHERE generation.id = ?
                         GROUP BY generation.embedding_dimension
                        """)) {
            statement.setObject(1, generationId);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt("embedding_dimension")).isEqualTo(expectedDimension);
                assertThat(result.getInt("embedding_count")).isEqualTo(expectedEmbeddingCount);
                assertThat(result.getInt("mismatch_count")).isZero();
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertLearningOrganizationSchema() throws SQLException {
        assertColumnsMatch("subjects", Map.of(
                "id", "uuid:NO", "user_id", "uuid:NO", "name", "character varying:NO",
                "description", "text:YES", "sort_order", "integer:YES",
                "status", "character varying:NO", "created_at", "timestamp with time zone:NO",
                "updated_at", "timestamp with time zone:NO"));
        assertColumnsMatch("topics", Map.of(
                "id", "uuid:NO", "subject_id", "uuid:NO", "name", "character varying:NO",
                "description", "text:YES", "status", "character varying:NO",
                "created_at", "timestamp with time zone:NO", "updated_at", "timestamp with time zone:NO"));
        assertColumnsMatch("subtopics", Map.of(
                "id", "uuid:NO", "topic_id", "uuid:NO", "name", "character varying:NO",
                "description", "text:YES", "sort_order", "integer:YES",
                "status", "character varying:NO", "created_at", "timestamp with time zone:NO",
                "updated_at", "timestamp with time zone:NO"));
        assertConstraintColumns("subjects", "PRIMARY KEY", List.of("id"));
        assertConstraintColumns("topics", "PRIMARY KEY", List.of("id"));
        assertConstraintColumns("subtopics", "PRIMARY KEY", List.of("id"));
        assertForeignKey("subjects", "user_id", "users", "id", "RESTRICT");
        assertForeignKey("topics", "subject_id", "subjects", "id", "RESTRICT");
        assertForeignKey("subtopics", "topic_id", "topics", "id", "RESTRICT");
        assertIndex("subjects", "uq_subjects_user_lower_name", true, "user_id", "lower((name)::text)");
        assertIndex("topics", "idx_topics_subject_id", false, "subject_id");
        assertIndex("subtopics", "idx_subtopics_topic_id", false, "topic_id");
        assertStatusCheck("subjects", "chk_subjects_status");
        assertStatusCheck("topics", "chk_topics_status");
        assertStatusCheck("subtopics", "chk_subtopics_status");
        assertInvalidStatusesRejected();
        assertNoRecursiveSubtopicRelationship();
    }

    private static void assertMaterialFoundationSchema() throws SQLException {
        assertColumnsMatch("materials", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("user_id", "uuid:NO"),
                Map.entry("title", "character varying:NO"),
                Map.entry("material_type", "character varying:NO"),
                Map.entry("original_filename", "character varying:YES"),
                Map.entry("mime_type", "character varying:YES"),
                Map.entry("storage_key", "character varying:YES"),
                Map.entry("status", "character varying:NO"),
                Map.entry("active_version_id", "uuid:YES"),
                Map.entry("created_at", "timestamp with time zone:NO"),
                Map.entry("updated_at", "timestamp with time zone:NO")));
        assertColumnsMatch("material_versions", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("material_id", "uuid:NO"),
                Map.entry("version_number", "integer:NO"),
                Map.entry("storage_key", "character varying:YES"),
                Map.entry("file_size_bytes", "bigint:YES"),
                Map.entry("page_count", "integer:YES"),
                Map.entry("content_hash", "character varying:YES"),
                Map.entry("processing_status", "character varying:NO"),
                Map.entry("processing_progress", "numeric:YES"),
                Map.entry("extraction_method", "character varying:YES"),
                Map.entry("extraction_quality", "character varying:YES"),
                Map.entry("indexed_generation_id", "uuid:YES"),
                Map.entry("indexed_processing_version", "character varying:YES"),
                Map.entry("activated_at", "timestamp with time zone:YES"),
                Map.entry("created_at", "timestamp with time zone:NO")));
        assertNumericPrecision("material_versions", "processing_progress", 5, 2);
        assertNamedConstraint("materials", "pk_materials", "PRIMARY KEY (id)", null);
        assertNamedConstraint("materials", "fk_materials_user", "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("material_versions", "pk_material_versions", "PRIMARY KEY (id)", null);
        assertNamedConstraint("material_versions", "fk_material_versions_material",
                "FOREIGN KEY (material_id) REFERENCES materials(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("material_versions", "uq_material_versions_material_version_number",
                "UNIQUE (material_id, version_number)", null);
        assertNamedConstraint("material_versions", "uq_material_versions_material_id_id",
                "UNIQUE (material_id, id)", null);
        assertNamedConstraint("materials", "fk_materials_active_version",
                "FOREIGN KEY (id, active_version_id) REFERENCES material_versions(material_id, id) ON DELETE RESTRICT",
                "r");
        assertNamedConstraint("material_versions", "chk_material_versions_version_number",
                "CHECK ((version_number >= 1))", null);
        assertNamedConstraint("material_versions", "chk_material_versions_file_size",
                "CHECK ((file_size_bytes >= 0))", null);
        assertNamedConstraint("material_versions", "chk_material_versions_page_count",
                "CHECK ((page_count >= 0))", null);
        assertIndex("materials", "idx_materials_user_status", false, "user_id", "status");
        assertIndex("material_versions", "idx_material_versions_material_processing_status", false,
                "material_id", "processing_status");
        assertNoMaterialVocabularyOrProgressChecks();
    }

    private static void assertMaterialTopicLinkSchema() throws SQLException {
        assertColumnsMatch("material_topic_links", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("topic_id", "uuid:NO"),
                Map.entry("material_id", "uuid:NO"),
                Map.entry("material_version_id", "uuid:YES"),
                Map.entry("document_node_id", "uuid:YES"),
                Map.entry("link_origin", "character varying:NO"),
                Map.entry("status", "character varying:NO"),
                Map.entry("created_at", "timestamp with time zone:NO"),
                Map.entry("updated_at", "timestamp with time zone:NO")));
        assertNamedConstraint("material_topic_links", "pk_material_topic_links", "PRIMARY KEY (id)", null);
        assertNamedConstraint("material_topic_links", "fk_material_topic_links_topic",
                "FOREIGN KEY (topic_id) REFERENCES topics(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("material_topic_links", "fk_material_topic_links_material",
                "FOREIGN KEY (material_id) REFERENCES materials(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("material_topic_links", "fk_material_topic_links_material_version",
                "FOREIGN KEY (material_id, material_version_id) REFERENCES material_versions(material_id, id) ON DELETE RESTRICT",
                "r");
        assertNamedConstraint("material_topic_links", "chk_material_topic_links_document_node_requires_version",
                "CHECK (((document_node_id IS NULL) OR (material_version_id IS NOT NULL)))", null);
        assertNamedConstraint("material_topic_links", "fk_material_topic_links_node_same_version",
                "FOREIGN KEY (document_node_id, material_version_id) REFERENCES document_nodes(id, material_version_id) ON DELETE RESTRICT",
                "r");
        assertIndex("material_topic_links", "idx_material_topic_links_topic_status", false, "topic_id", "status");
        assertIndex("material_topic_links", "uq_material_topic_links_active_exact_target", true,
                "topic_id", "material_id", "material_version_id", "document_node_id",
                "NULLS NOT DISTINCT", "WHERE ((status)::text = 'ACTIVE'::text)");
        assertMaterialTopicLinkVocabularyChecks();
    }

    private static void assertProcessingJobSchema() throws SQLException {
        assertColumnsMatch("processing_jobs", Map.ofEntries(
                Map.entry("id", "uuid:NO"),
                Map.entry("user_id", "uuid:NO"),
                Map.entry("material_version_id", "uuid:YES"),
                Map.entry("job_type", "character varying:NO"),
                Map.entry("status", "character varying:NO"),
                Map.entry("priority", "integer:NO"),
                Map.entry("progress", "numeric:YES"),
                Map.entry("progress_current", "bigint:YES"),
                Map.entry("progress_total", "bigint:YES"),
                Map.entry("attempt_count", "integer:NO"),
                Map.entry("max_attempts", "integer:NO"),
                Map.entry("locked_at", "timestamp with time zone:YES"),
                Map.entry("locked_by", "character varying:YES"),
                Map.entry("next_attempt_at", "timestamp with time zone:YES"),
                Map.entry("last_heartbeat_at", "timestamp with time zone:YES"),
                Map.entry("processing_version", "character varying:NO"),
                Map.entry("error_code", "character varying:YES"),
                Map.entry("error_message", "text:YES"),
                Map.entry("created_at", "timestamp with time zone:NO"),
                Map.entry("started_at", "timestamp with time zone:YES"),
                Map.entry("completed_at", "timestamp with time zone:YES"),
                Map.entry("updated_at", "timestamp with time zone:NO")));
        assertNumericPrecision("processing_jobs", "progress", 5, 2);
        assertColumnDefault("processing_jobs", "attempt_count", "0");
        assertNamedConstraint("processing_jobs", "pk_processing_jobs", "PRIMARY KEY (id)", null);
        assertNamedConstraint("processing_jobs", "fk_processing_jobs_user",
                "FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE RESTRICT", "r");
        assertNamedConstraint("processing_jobs", "fk_processing_jobs_material_version",
                "FOREIGN KEY (material_version_id) REFERENCES material_versions(id) ON DELETE RESTRICT", "r");
        assertCheckConstraintContains("processing_jobs", "chk_processing_jobs_status",
                "PENDING", "RUNNING", "RETRY", "COMPLETED", "FAILED", "CANCELLED");
        assertCheckConstraintContains("processing_jobs", "chk_processing_jobs_job_type",
                "MATERIAL_VALIDATE", "MATERIAL_EXTRACT", "STRUCTURE_DETECT", "VISUAL_EXTRACT",
                "NORMALIZE", "CHUNK", "EMBED", "INDEX", "ACTIVATE", "REINDEX", "CLEANUP");
        assertCheckConstraintContains("processing_jobs", "chk_processing_jobs_progress", "progress");
        assertCheckConstraintContains("processing_jobs", "chk_processing_jobs_progress_counts",
                "progress_current", "progress_total");
        assertCheckConstraintContains("processing_jobs", "chk_processing_jobs_attempt_count", "attempt_count");
        assertCheckConstraintContains("processing_jobs", "chk_processing_jobs_max_attempts", "max_attempts");
        assertCheckConstraintContains("processing_jobs", "chk_processing_jobs_attempt_limit",
                "attempt_count", "max_attempts");
        assertIndex("processing_jobs", "uq_processing_jobs_active_material_version_stage", true,
                "material_version_id", "job_type", "processing_version", "PENDING", "RUNNING", "RETRY");
        assertIndex("processing_jobs", "idx_processing_jobs_pending_claim_fifo", false,
                "created_at", "id", "status", "PENDING", "attempt_count", "max_attempts");
        assertIndex("processing_jobs", "idx_processing_jobs_retry_due", false,
                "next_attempt_at", "created_at", "id", "RETRY", "attempt_count", "max_attempts");
        assertIndex("processing_jobs", "idx_processing_jobs_running_heartbeat", false,
                "COALESCE", "last_heartbeat_at", "locked_at", "started_at", "updated_at", "created_at",
                "id", "RUNNING", "attempt_count", "max_attempts");
    }

    private static void assertMaterialTopicLinkVocabularyChecks() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT conname, pg_get_constraintdef(oid) AS definition
                        FROM pg_constraint
                        WHERE conrelid = 'public.material_topic_links'::regclass
                          AND conname IN ('chk_material_topic_links_origin', 'chk_material_topic_links_status')
                        ORDER BY conname
                        """);
                var result = statement.executeQuery()) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString("conname")).isEqualTo("chk_material_topic_links_origin");
            assertThat(result.getString("definition")).contains(
                    "USER_SELECTED", "STRUCTURE_DETECTED", "SYSTEM_SUGGESTED", "AI_ASSISTED");
            assertThat(result.next()).isTrue();
            assertThat(result.getString("conname")).isEqualTo("chk_material_topic_links_status");
            assertThat(result.getString("definition")).contains("ACTIVE", "DISMISSED", "ARCHIVED");
            assertThat(result.next()).isFalse();
        }
    }

    private static void assertNumericPrecision(
            String tableName, String columnName, int precision, int scale) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT numeric_precision, numeric_scale
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, columnName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getInt("numeric_precision")).isEqualTo(precision);
                assertThat(result.getInt("numeric_scale")).isEqualTo(scale);
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertColumnDefault(String tableName, String columnName, String expectedFragment)
            throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT column_default
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = ? AND column_name = ?
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, columnName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getString("column_default")).contains(expectedFragment);
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertCheckConstraintContains(
            String tableName, String constraintName, String... definitionFragments) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT pg_get_constraintdef(oid) AS definition
                        FROM pg_constraint
                        WHERE conrelid = ('public.' || ?)::regclass AND conname = ? AND contype = 'c'
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, constraintName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getString("definition")).contains(definitionFragments);
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertNamedConstraint(
            String tableName, String constraintName, String expectedDefinition, String expectedDeleteAction)
            throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT pg_get_constraintdef(oid) AS definition, confdeltype
                        FROM pg_constraint
                        WHERE conrelid = ('public.' || ?)::regclass AND conname = ?
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, constraintName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getString("definition")).isEqualTo(expectedDefinition);
                if (expectedDeleteAction != null) {
                    assertThat(result.getString("confdeltype")).isEqualTo(expectedDeleteAction);
                }
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertNoMaterialVocabularyOrProgressChecks() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT conname
                        FROM pg_constraint
                        WHERE conrelid IN ('public.materials'::regclass, 'public.material_versions'::regclass)
                          AND contype = 'c'
                        ORDER BY conname
                        """)) {
            var constraints = new ArrayList<String>();
            while (result.next()) constraints.add(result.getString("conname"));
            assertThat(constraints).containsExactly(
                    "chk_material_version_index_binding",
                    "chk_material_versions_file_size",
                    "chk_material_versions_page_count",
                    "chk_material_versions_version_number");
        }
    }

    private static void assertColumnsMatch(String tableName, Map<String, String> expected)
            throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT column_name, data_type, is_nullable
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = ?
                        ORDER BY ordinal_position
                        """)) {
            statement.setString(1, tableName);
            try (var result = statement.executeQuery()) {
                var actual = new java.util.LinkedHashMap<String, String>();
                while (result.next()) {
                    actual.put(result.getString("column_name"),
                            result.getString("data_type") + ":" + result.getString("is_nullable"));
                }
                assertThat(actual).containsExactlyInAnyOrderEntriesOf(expected);
            }
        }
    }

    private static void assertForeignKey(String tableName, String childColumn,
            String parentTable, String parentColumn, String deleteRule) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT kcu.column_name, ccu.table_name, ccu.column_name, rc.delete_rule
                        FROM information_schema.table_constraints tc
                        JOIN information_schema.key_column_usage kcu
                          ON tc.constraint_schema = kcu.constraint_schema
                         AND tc.constraint_name = kcu.constraint_name
                        JOIN information_schema.constraint_column_usage ccu
                          ON tc.constraint_schema = ccu.constraint_schema
                         AND tc.constraint_name = ccu.constraint_name
                        JOIN information_schema.referential_constraints rc
                          ON tc.constraint_schema = rc.constraint_schema
                         AND tc.constraint_name = rc.constraint_name
                        WHERE tc.table_schema = 'public' AND tc.table_name = ?
                          AND tc.constraint_type = 'FOREIGN KEY'
                        """)) {
            statement.setString(1, tableName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getString(1)).isEqualTo(childColumn);
                assertThat(result.getString(2)).isEqualTo(parentTable);
                assertThat(result.getString(3)).isEqualTo(parentColumn);
                assertThat(result.getString(4)).isEqualTo(deleteRule);
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertIndex(String tableName, String indexName, boolean unique,
            String... definitionFragments) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT indexdef FROM pg_indexes
                        WHERE schemaname = 'public' AND tablename = ? AND indexname = ?
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, indexName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                String definition = result.getString("indexdef");
                if (unique) assertThat(definition).containsIgnoringCase("UNIQUE INDEX");
                else assertThat(definition).doesNotContainIgnoringCase("UNIQUE INDEX");
                assertThat(definition).contains(definitionFragments);
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertStatusCheck(String tableName, String constraintName) throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT pg_get_constraintdef(oid) AS definition
                        FROM pg_constraint
                        WHERE conrelid = ('public.' || ?)::regclass AND conname = ? AND contype = 'c'
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, constraintName);
            try (var result = statement.executeQuery()) {
                assertThat(result.next()).isTrue();
                assertThat(result.getString("definition")).contains("ACTIVE", "ARCHIVED", "status");
                assertThat(result.next()).isFalse();
            }
        }
    }

    private static void assertInvalidStatusesRejected() throws SQLException {
        UUID userId = UUID.randomUUID();
        UUID subjectId = UUID.randomUUID();
        UUID topicId = UUID.randomUUID();
        UUID subtopicId = UUID.randomUUID();
        try (var connection = openPostgresConnection(); var statement = connection.createStatement()) {
            statement.executeUpdate("""
                    INSERT INTO users (id, email, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'ACTIVE', now(), now())
                    """.formatted(userId, "status-check-" + userId + "@example.test"));
            statement.executeUpdate("""
                    INSERT INTO subjects (id, user_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Subject', 'ACTIVE', now(), now())
                    """.formatted(subjectId, userId));
            statement.executeUpdate("""
                    INSERT INTO topics (id, subject_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Topic', 'ACTIVE', now(), now())
                    """.formatted(topicId, subjectId));
            statement.executeUpdate("""
                    INSERT INTO subtopics (id, topic_id, name, status, created_at, updated_at)
                    VALUES ('%s', '%s', 'Subtopic', 'ACTIVE', now(), now())
                    """.formatted(subtopicId, topicId));
            assertThatThrownBy(() -> statement.executeUpdate(
                    "UPDATE subjects SET status = 'INVALID' WHERE id = '" + subjectId + "'"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(
                    "UPDATE topics SET status = 'INVALID' WHERE id = '" + topicId + "'"))
                    .isInstanceOf(SQLException.class);
            assertThatThrownBy(() -> statement.executeUpdate(
                    "UPDATE subtopics SET status = 'INVALID' WHERE id = '" + subtopicId + "'"))
                    .isInstanceOf(SQLException.class);
        }
    }

    private static void assertNoRecursiveSubtopicRelationship() throws SQLException {
        try (var connection = openPostgresConnection(); var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT COUNT(*) FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = 'subtopics'
                          AND column_name = 'parent_subtopic_id'
                        """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getInt(1)).isZero();
        }
    }

    private static void assertSpringSessionSchema() throws SQLException {
        assertConstraintColumns("spring_session", "PRIMARY KEY", List.of("primary_id"));
        assertConstraintColumns("spring_session_attributes", "PRIMARY KEY",
                List.of("session_primary_id", "attribute_name"));
        assertSpringSessionIndexes();
        assertSpringSessionAttributesForeignKey();
    }

    private static void assertSpringSessionIndexes() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                    SELECT indexname, indexdef
                    FROM pg_indexes
                    WHERE schemaname = 'public' AND tablename = ?
                    ORDER BY indexname
                    """)) {
            statement.setString(1, "spring_session");
            try (var result = statement.executeQuery()) {
                var indexes = new java.util.LinkedHashMap<String, String>();
                while (result.next()) {
                    indexes.put(result.getString("indexname"), result.getString("indexdef"));
                }
                assertThat(indexes.keySet()).contains(
                        "spring_session_ix1", "spring_session_ix2", "spring_session_ix3");
                assertThat(indexes.get("spring_session_ix1")).containsIgnoringCase("UNIQUE");
                assertThat(indexes.get("spring_session_ix1")).containsIgnoringCase("session_id");
                assertThat(indexes.get("spring_session_ix2")).containsIgnoringCase("expiry_time");
                assertThat(indexes.get("spring_session_ix3")).containsIgnoringCase("principal_name");
            }
        }
    }

    private static void assertSpringSessionAttributesForeignKey() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT kcu.column_name AS child_column,
                           ccu.table_name AS parent_table,
                           ccu.column_name AS parent_column,
                           rc.delete_rule
                    FROM information_schema.table_constraints tc
                    JOIN information_schema.key_column_usage kcu
                      ON tc.constraint_catalog = kcu.constraint_catalog
                     AND tc.constraint_schema = kcu.constraint_schema
                     AND tc.constraint_name = kcu.constraint_name
                    JOIN information_schema.constraint_column_usage ccu
                      ON tc.constraint_catalog = ccu.constraint_catalog
                     AND tc.constraint_schema = ccu.constraint_schema
                     AND tc.constraint_name = ccu.constraint_name
                    JOIN information_schema.referential_constraints rc
                      ON tc.constraint_catalog = rc.constraint_catalog
                     AND tc.constraint_schema = rc.constraint_schema
                     AND tc.constraint_name = rc.constraint_name
                    WHERE tc.table_schema = 'public'
                      AND tc.table_name = 'spring_session_attributes'
                      AND tc.constraint_type = 'FOREIGN KEY'
                    """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getString("child_column")).isEqualTo("session_primary_id");
            assertThat(result.getString("parent_table")).isEqualTo("spring_session");
            assertThat(result.getString("parent_column")).isEqualTo("primary_id");
            assertThat(result.getString("delete_rule")).isEqualTo("CASCADE");
            assertThat(result.next()).isFalse();
        }
    }

    private static void assertPasswordCredentialContract() throws SQLException {
        try (var connection = openPostgresConnection(); var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT column_name, data_type, is_nullable
                    FROM information_schema.columns
                    WHERE table_schema='public' AND table_name='user_password_credentials'
                    ORDER BY ordinal_position
                    """)) {
            var actual = new java.util.LinkedHashMap<String, String>();
            while (result.next()) actual.put(result.getString(1), result.getString(2) + ":" + result.getString(3));
            assertThat(actual).containsExactlyInAnyOrderEntriesOf(Map.of(
                    "user_id", "uuid:NO", "password_hash", "character varying:NO",
                    "created_at", "timestamp with time zone:NO", "updated_at", "timestamp with time zone:NO"));
        }
    }

    private static void assertPasswordCredentialPrimaryKey() throws SQLException {
        assertConstraintColumns("user_password_credentials", "PRIMARY KEY", List.of("user_id"));
    }

    private static void assertPasswordCredentialForeignKey() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                    SELECT kcu.column_name AS child_column,
                           ccu.table_name AS parent_table,
                           ccu.column_name AS parent_column,
                           rc.delete_rule
                    FROM information_schema.table_constraints tc
                    JOIN information_schema.key_column_usage kcu
                      ON tc.constraint_catalog = kcu.constraint_catalog
                     AND tc.constraint_schema = kcu.constraint_schema
                     AND tc.constraint_name = kcu.constraint_name
                    JOIN information_schema.constraint_column_usage ccu
                      ON tc.constraint_catalog = ccu.constraint_catalog
                     AND tc.constraint_schema = ccu.constraint_schema
                     AND tc.constraint_name = ccu.constraint_name
                    JOIN information_schema.referential_constraints rc
                      ON tc.constraint_catalog = rc.constraint_catalog
                     AND tc.constraint_schema = rc.constraint_schema
                     AND tc.constraint_name = rc.constraint_name
                    WHERE tc.table_schema = 'public'
                      AND tc.table_name = 'user_password_credentials'
                      AND tc.constraint_type = 'FOREIGN KEY'
                    ORDER BY kcu.ordinal_position
                    """)) {
            var actual = new ArrayList<ForeignKeyMetadata>();
            while (result.next()) {
                actual.add(new ForeignKeyMetadata(
                        result.getString("child_column"),
                        result.getString("parent_table"),
                        result.getString("parent_column"),
                        result.getString("delete_rule")));
            }
            assertThat(actual).containsExactly(
                    new ForeignKeyMetadata("user_id", "users", "id", "CASCADE"));
        }
    }

    private static void assertUsersColumnsMatchContract() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT column_name, data_type, is_nullable
                        FROM information_schema.columns
                        WHERE table_schema = 'public' AND table_name = 'users'
                        ORDER BY ordinal_position
                        """)) {
            var expected = Map.of(
                    "id", "uuid:NO",
                    "email", "character varying:NO",
                    "display_name", "character varying:YES",
                    "status", "character varying:NO",
                    "created_at", "timestamp with time zone:NO",
                    "updated_at", "timestamp with time zone:NO");
            var actual = new java.util.LinkedHashMap<String, String>();
            while (result.next()) {
                actual.put(result.getString("column_name"),
                        result.getString("data_type") + ":" + result.getString("is_nullable"));
            }
            assertThat(actual).containsExactlyInAnyOrderEntriesOf(expected);
        }
    }

    private static void assertUsersPrimaryKey() throws SQLException {
        assertConstraintColumns("users", "PRIMARY KEY", List.of("id"));
    }

    private static void assertUsersEmailUniqueConstraint() throws SQLException {
        assertConstraintColumns("users", "UNIQUE", List.of("email"));
    }

    private static void assertUsersHasNoCheckConstraint() throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.createStatement();
                var result = statement.executeQuery("""
                        SELECT COUNT(*)
                        FROM pg_constraint
                        WHERE conrelid = 'public.users'::regclass
                          AND contype = 'c'
                        """)) {
            assertThat(result.next()).isTrue();
            assertThat(result.getInt(1)).isZero();
        }
    }

    private static void assertConstraintColumns(
            String tableName, String constraintType, List<String> expectedColumns)
            throws SQLException {
        try (var connection = openPostgresConnection();
                var statement = connection.prepareStatement("""
                        SELECT tc.constraint_name, kcu.column_name
                        FROM information_schema.table_constraints tc
                        JOIN information_schema.key_column_usage kcu
                          ON tc.constraint_catalog = kcu.constraint_catalog
                         AND tc.constraint_schema = kcu.constraint_schema
                         AND tc.constraint_name = kcu.constraint_name
                        WHERE tc.table_schema = 'public'
                          AND tc.table_name = ?
                          AND tc.constraint_type = ?
                        ORDER BY tc.constraint_name, kcu.ordinal_position
                        """)) {
            statement.setString(1, tableName);
            statement.setString(2, constraintType);
            try (var result = statement.executeQuery()) {
                var actual = new java.util.LinkedHashMap<String, List<String>>();
                while (result.next()) {
                    actual.computeIfAbsent(result.getString("constraint_name"), ignored -> new ArrayList<>())
                            .add(result.getString("column_name"));
                }
                assertThat(actual)
                        .as("Expected exactly one %s constraint on %s", constraintType, tableName)
                        .hasSize(1);
                assertThat(actual.values()).containsExactly(expectedColumns);
            }
        }
    }

    private record ForeignKeyMetadata(
            String childColumn, String parentTable, String parentColumn, String deleteRule) {}
}
