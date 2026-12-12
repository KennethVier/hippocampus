package com.hippocampus.learning.api;

import static com.hippocampus.testing.security.OwnershipAssertions.collectionContainsOwnedAndExcludesForeign;
import static com.hippocampus.testing.security.OwnershipAssertions.notFoundWithoutForeignData;
import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.SQLException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import com.hippocampus.identity.infrastructure.persistence.UserRepository;
import com.hippocampus.learning.application.PersistActivityResponse;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivity;
import com.hippocampus.learning.domain.LearningActivityType;
import com.hippocampus.learning.domain.LearningDifficulty;
import com.hippocampus.learning.domain.LearningObjective;
import com.hippocampus.learning.domain.LearningObjectiveStatus;
import com.hippocampus.learning.domain.LearningStage;
import com.hippocampus.learning.domain.StudyMission;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.learning.domain.StudyMissionStatus;
import com.hippocampus.learning.port.ActivityAiTaskPort;
import com.hippocampus.learning.port.ActivityEvidencePort;
import com.hippocampus.learning.port.StudyMissionRepository;
import com.hippocampus.progress.domain.StudentAttempt;
import com.hippocampus.progress.port.LearningEvidenceReader;
import com.hippocampus.review.domain.ReviewRecord;
import com.hippocampus.review.port.ReviewRepository;
import com.hippocampus.testing.PostgresIntegrationTestSupport;
import com.hippocampus.testing.security.OwnershipTestUser;
import com.hippocampus.testing.security.OwnershipTestUsers;

import tools.jackson.databind.ObjectMapper;

class ReviewQueuePostgresIntegrationTests extends PostgresIntegrationTestSupport {
    private static final Instant NOW = Instant.parse("2026-12-01T03:00:00Z");
    private static final long DAY = 86_400L;

    @BeforeEach
    void resetDatabase() throws SQLException {
        resetPostgresSchema();
    }

    @Test
    void progressReadsOnlyOwnedProjectionsWithExactNullableTargetIdentity() throws Exception {
        try (var context = startApplication()) {
            var jdbc = context.getBean(JdbcClient.class);
            var users = users(context, "progress-evidence");
            var owned = topic(jdbc, users.userA(), "Owned topic");
            var sub = subtopic(jdbc, owned, "Owned subtopic", "same concept");
            var topicConcept = new Scope(owned.user(), owned.topicId(), null, sub.concept());
            var other = topic(jdbc, users.userB(), "Foreign topic");
            observe(context, topicConcept, NOW.minusSeconds(10), "CORRECT",
                    LearningActivityType.APPLY, LearningActionType.APPLY);
            observe(context, sub, NOW.minusSeconds(5), "CORRECT");
            observe(context, other, NOW.minusSeconds(2), "INCORRECT");

            var reads = context.getBean(LearningEvidenceReader.class);
            assertThat(reads.findOwnedTarget(users.userA().userId(), owned.topicId(), null, sub.concept()))
                    .singleElement().satisfies(row -> assertThat(row.projectionKey().subtopicId()).isNull());
            assertThat(reads.findOwnedTarget(users.userA().userId(), owned.topicId(), sub.subtopicId(), sub.concept()))
                    .singleElement().satisfies(row -> assertThat(row.projectionKey().subtopicId()).isEqualTo(sub.subtopicId()));
            assertThat(reads.findOwnedTarget(users.userA().userId(), other.topicId(), null, other.concept())).isEmpty();
            assertThat(reads.findOwnedTarget(users.userA().userId(), owned.topicId(), null, "another concept")).isEmpty();
            assertThat(reads.findOwnedTarget(users.userB().userId(), owned.topicId(), null, sub.concept())).isEmpty();

            var mvc = mvc(context);
            mvc.perform(get("/api/progress")).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/progress").with(authenticatedAs(users.userA()))
                            .param("userId", users.userB().userId().toString()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                    .andExpect(jsonPath("$[0].topicName").value("Owned topic"))
                    .andExpect(jsonPath("$[0].conceptKey").value("same concept"))
                    .andExpect(jsonPath("$[0].subtopicId").doesNotExist())
                    .andExpect(jsonPath("$[0].dimension").value("APPLICATION"))
                    .andExpect(jsonPath("$[0].lastObservedAt").value(NOW.minusSeconds(10).toString()))
                    .andExpect(jsonPath("$[0].supportingEventCount").value(1))
                    .andExpect(jsonPath("$[1].subtopicId").value(sub.subtopicId().toString()))
                    .andExpect(jsonPath("$[1].dimension").value("RETRIEVAL"))
                    .andExpect(jsonPath("$[0].userId").doesNotHaveJsonPath())
                    .andExpect(jsonPath("$[0].responseText").doesNotHaveJsonPath());
            mvc.perform(get("/api/progress").with(authenticatedAs(users.userB())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1))
                    .andExpect(jsonPath("$[0].topicName").value("Foreign topic"));
        }
    }

    @Test
    void filtersScopesAndUnsupportedLinksAndOrdersDueReviewsAtTheExactBoundary() throws Exception {
        try (var context = startApplication()) {
            var users = users(context, "review-queue");
            var mvc = mvc(context);
            var jdbc = context.getBean(JdbcClient.class);
            var owned = topic(jdbc, users.userA(), "Cardiovascular physiology");
            var first = subtopic(jdbc, owned, "Arterial flow", "flow");
            var second = subtopic(jdbc, owned, "Venous flow", "flow");
            var otherConcept = new Scope(first.user(), first.topicId(), first.subtopicId(), "different concept");
            var pulmonary = topic(jdbc, users.userA(), "Pulmonary physiology");
            var otherTopic = new Scope(pulmonary.user(), pulmonary.topicId(), null, first.concept());
            var foreignTopic = topic(jdbc, users.userB(), "Foreign topic marker");
            var foreign = new Scope(foreignTopic.user(), foreignTopic.topicId(), null, first.concept());
            UUID observed = observe(context, first, NOW.minusSeconds(DAY), "INCORRECT");
            observe(context, second, NOW.minusSeconds(DAY), "INCORRECT");
            observe(context, otherConcept, NOW.minusSeconds(2 * DAY), "INCORRECT");
            observe(context, owned, NOW.minusSeconds(5 * DAY), "CORRECT");
            observe(context, otherTopic, NOW.minusSeconds(3 * DAY), "CORRECT");
            observe(context, otherTopic, NOW.minusSeconds(2 * DAY), "CORRECT");
            observe(context, foreign, NOW.minusSeconds(2 * DAY), "INCORRECT");
            UUID unsupported = insertUnsupportedReview(jdbc, second, observed);
            UUID wrongConcept = insertUnsupportedReview(jdbc, otherConcept, observed);
            UUID noEvidence = insertUnsupportedReview(jdbc, owned, null);
            // The mismatched provenance must not make a review startable or visible.
            mvc.perform(get("/api/reviews").with(authenticatedAs(users.userA())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
            mvc.perform(post("/api/reviews/{id}/start", unsupported).with(authenticatedAs(users.userA())).with(csrf()))
                    .andExpect(status().isConflict());
            assertThat(count(jdbc, "review_records")).isEqualTo(3);
            var unsupportedIds = List.of(unsupported, wrongConcept, noEvidence);
            jdbc.sql("DELETE FROM review_evidence_links WHERE review_record_id IN (:ids)").param("ids", unsupportedIds).update();
            jdbc.sql("DELETE FROM review_records WHERE id IN (:ids)").param("ids", unsupportedIds).update();

            refresh(mvc, users.userB());
            refresh(mvc, users.userA());
            var repository = context.getBean(ReviewRepository.class);
            var due = repository.findDue(users.userA().userId(), NOW);
            assertThat(due).hasSize(4);
            assertThat(due.getFirst().target().conceptKey()).isEqualTo(otherConcept.concept());
            assertThat(due.subList(1, 3)).extracting(ReviewRecord::id).containsExactlyElementsOf(
                    jdbc.sql("SELECT id FROM review_records WHERE user_id = ? AND eligible_at = ? ORDER BY id")
                            .params(users.userA().userId(), NOW.atOffset(ZoneOffset.UTC)).query(UUID.class).list());
            assertThat(due.getLast().target().subtopicId()).isNull();
            assertThat(repository.findDue(users.userA().userId(), NOW.minusNanos(1))).hasSize(2);
            assertThat(count(jdbc, "review_records")).isEqualTo(6);
            UUID pending = jdbc.sql("SELECT id FROM review_records WHERE topic_id = ? AND status = 'PENDING'")
                    .param(otherTopic.topicId()).query(UUID.class).single();
            mvc.perform(get("/api/reviews").with(authenticatedAs(users.userA())))
                    .andExpect(collectionContainsOwnedAndExcludesForeign("Cardiovascular physiology",
                            "Foreign topic marker", pending.toString()));
            mvc.perform(post("/api/reviews/{id}/start", pending).with(authenticatedAs(users.userA())).with(csrf()))
                    .andExpect(status().isConflict());

            Instant later = NOW.plusSeconds(5 * DAY);
            context.getBean(ReviewTestClock.class).set(later);
            UUID strongerObservation = observe(context, otherConcept, later, "CORRECT");
            refresh(mvc, users.userA());
            var refreshed = repository.findDue(users.userA().userId(), later);
            assertThat(refreshed)
                    .extracting(ReviewRecord::id).contains(pending);
            assertThat(refreshed.stream().filter(review -> review.id().equals(due.getFirst().id())).findFirst())
                    .hasValueSatisfying(review -> {
                        assertThat(review.eligibleAt()).isEqualTo(due.getFirst().eligibleAt());
                        assertThat(review.supportingEventIds()).containsExactly(strongerObservation);
                    });
            assertThat(count(jdbc, "review_records")).isEqualTo(6);
        }
    }

    @Test
    void authenticatesEndpointsAndSerializesRefreshAndStartWithoutDuplicateMissions() throws Exception {
        try (var context = startApplication()) {
            var users = users(context, "review-concurrency");
            var mvc = mvc(context);
            var jdbc = context.getBean(JdbcClient.class);
            var scope = subtopic(jdbc, topic(jdbc, users.userA(), "Review owner marker"), "Valve function", "aortic-valve");
            observe(context, scope, NOW.minusSeconds(2 * DAY), "INCORRECT");
            UUID source = source(jdbc, scope.user(), scope.topicId());
            source(jdbc, users.userB(), scope.topicId());
            source(jdbc, scope.user(), topic(jdbc, scope.user(), "Unrelated topic").topicId());

            mvc.perform(get("/api/reviews")).andExpect(status().isUnauthorized());
            mvc.perform(post("/api/reviews/refresh").with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(post("/api/reviews/refresh").with(authenticatedAs(scope.user())))
                    .andExpect(status().isForbidden());

            together(() -> refresh(mvc, scope.user()), () -> refresh(mvc, scope.user()));
            assertThat(count(jdbc, "review_records")).isOne();
            UUID reviewId = reviewId(jdbc, scope);
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(csrf())).andExpect(status().isUnauthorized());
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scope.user())))
                    .andExpect(status().isForbidden());
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(users.userB())).with(csrf()))
                    .andExpect(notFoundWithoutForeignData("Review owner marker", scope.concept()))
                    .andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
            mvc.perform(get("/api/reviews").with(authenticatedAs(users.userB())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));

            var ids = together(() -> start(mvc, context, scope.user(), reviewId),
                    () -> start(mvc, context, scope.user(), reviewId), () -> {
                        refresh(mvc, scope.user());
                        return start(mvc, context, scope.user(), reviewId);
                    });
            assertThat(ids).containsOnly(ids.getFirst());
            assertThat(count(jdbc, "review_records")).isOne();
            assertThat(count(jdbc, "review_evidence_links")).isOne();
            UUID missionId = ids.getFirst();
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            var mission = mission(context, scope, missionId);
            assertThat(mission.reviewRecordId()).isEqualTo(reviewId);
            assertThat(mission.subtopicId()).isEqualTo(scope.subtopicId());
            assertThat(mission.objectives().getFirst().conceptKey()).isEqualTo(scope.concept());
            assertThat(mission.materials()).hasSize(1);
            assertThat(mission.activities()).singleElement().satisfies(activity -> {
                assertThat(activity.representedActionType()).isEqualTo(LearningActionType.RETRIEVE);
                assertThat(activity.sourceReferenceIds()).containsExactly(source);
            });
            assertThat(jdbc.sql("SELECT count(*) FROM study_missions WHERE review_record_id = ?")
                    .param(reviewId).query(Integer.class).single()).isOne();
        }
    }

    @Test
    void rollsBackLinkAndCompletionAndUsesTheNormalDeterministicAttemptAndClosurePath() throws Exception {
        try (var context = startApplication()) {
            var scope = topic(context.getBean(JdbcClient.class), users(context, "review-completion").userA(), "Renal physiology");
            var mvc = mvc(context);
            var jdbc = context.getBean(JdbcClient.class);
            observe(context, scope, NOW.minusSeconds(2 * DAY), "INCORRECT");
            source(jdbc, scope.user(), scope.topicId());
            refresh(mvc, scope.user());
            UUID reviewId = reviewId(jdbc, scope);

            jdbc.sql("ALTER TABLE review_records ADD CONSTRAINT reject_start CHECK (status <> 'IN_PROGRESS')").update();
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().isInternalServerError());
            assertThat(count(jdbc, "study_missions")).isOne();
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("AVAILABLE");
            jdbc.sql("ALTER TABLE review_records DROP CONSTRAINT reject_start").update();

            UUID missionId = start(mvc, context, scope.user(), reviewId);
            var frozen = mission(context, scope, missionId).materials().getFirst();
            mvc.perform(post("/api/topics/" + scope.topicId() + "/study-mission")
                    .with(authenticatedAs(scope.user())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("""
                    {"objective":"Review Renal physiology","minutes":30,"materialId":"%s","versionId":"%s"}
                    """.formatted(frozen.materialId(), frozen.materialVersionId()))).andExpect(status().isConflict());
            UUID retrieval = mission(context, scope, missionId).currentActivityId();
            var answer = post("/api/study-missions/{id}/activities/{activity}/responses", missionId, retrieval)
                    .with(authenticatedAs(scope.user())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"selectedOption\":\"A\"}");
            mvc.perform(answer).andExpect(status().isOk());
            mvc.perform(answer).andExpect(status().isConflict());
            assertThat(count(jdbc, "evidence_events")).isEqualTo(2);
            assertThat(count(jdbc, "student_attempts")).isEqualTo(2);
            assertThat(jdbc.sql("SELECT concept_key FROM evidence_events WHERE learning_activity_id = ?")
                    .param(retrieval).query(String.class).single()).isEqualTo(scope.concept());
            continueMission(mvc, scope, missionId, retrieval);
            var feedback = mission(context, scope, missionId).activities().getLast();
            assertThat(feedback.representedActionType()).isEqualTo(LearningActionType.FEEDBACK);
            continueMission(mvc, scope, missionId, feedback.id());
            var reflection = mission(context, scope, missionId).activities().getLast();
            assertThat(reflection.representedActionType()).isEqualTo(LearningActionType.REFLECT);
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");

            jdbc.sql("ALTER TABLE review_records ADD CONSTRAINT reject_completion CHECK (status <> 'COMPLETED')").update();
            mvc.perform(continuation(scope, missionId, reflection.id())).andExpect(status().isInternalServerError());
            assertThat(mission(context, scope, missionId).status()).isEqualTo(StudyMissionStatus.ACTIVE);
            assertThat(mission(context, scope, missionId).activities().getLast().completedAt()).isNull();
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            jdbc.sql("ALTER TABLE review_records DROP CONSTRAINT reject_completion").update();

            continueMission(mvc, scope, missionId, reflection.id());
            assertThat(mission(context, scope, missionId).status()).isEqualTo(StudyMissionStatus.COMPLETED);
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("COMPLETED");
            assertThat(jdbc.sql("SELECT completed_at FROM review_records WHERE id = ?")
                    .param(reviewId).query(java.time.OffsetDateTime.class).single().toInstant()).isEqualTo(NOW);
            mvc.perform(continuation(scope, missionId, reflection.id())).andExpect(status().isConflict());
            assertThat(count(jdbc, "student_attempts")).isEqualTo(2);
            assertThat(count(jdbc, "evidence_events")).isEqualTo(2);
            assertThat(count(jdbc, "review_evidence_links")).isOne();
        }
    }

    @Test
    void pauseAndResumePreserveReviewAndStopRequiresStrictlyNewerEvidenceForThatDimension() throws Exception {
        try (var context = startApplication()) {
            var mvc = mvc(context);
            var jdbc = context.getBean(JdbcClient.class);
            var scope = topic(jdbc, users(context, "review-stop").userA(), "Cardiac output");
            Instant originalObservation = NOW.minusSeconds(2 * DAY);
            UUID evidenceId = observe(context, scope, originalObservation, "INCORRECT");
            source(jdbc, scope.user(), scope.topicId());
            refresh(mvc, scope.user());
            UUID reviewId = reviewId(jdbc, scope);
            UUID missionId = start(mvc, context, scope.user(), reviewId);

            lifecycle(mvc, scope, missionId, "pause");
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            assertThat(start(mvc, context, scope.user(), reviewId)).isEqualTo(missionId);
            lifecycle(mvc, scope, missionId, "resume");
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            lifecycle(mvc, scope, missionId, "pause");
            jdbc.sql("ALTER TABLE review_records ADD CONSTRAINT reject_stop CHECK (status <> 'CANCELLED')").update();
            mvc.perform(post("/api/study-missions/{id}/stop", missionId).with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().isInternalServerError());
            assertThat(mission(context, scope, missionId).status()).isEqualTo(StudyMissionStatus.PAUSED);
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            jdbc.sql("ALTER TABLE review_records DROP CONSTRAINT reject_stop").update();
            lifecycle(mvc, scope, missionId, "stop");
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("CANCELLED");
            assertThat(mission(context, scope, missionId).status()).isEqualTo(StudyMissionStatus.STOPPED);
            assertThat(jdbc.sql("SELECT completed_at IS NULL FROM review_records WHERE id = ?")
                    .param(reviewId).query(Boolean.class).single()).isTrue();
            mvc.perform(post("/api/study-missions/{id}/stop", missionId).with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("STUDY_MISSION_INVALID_TRANSITION"));
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().isConflict());
            assertThat(count(jdbc, "evidence_events")).isOne();
            assertThat(jdbc.sql("SELECT evidence_event_id FROM review_evidence_links WHERE review_record_id = ?")
                    .param(reviewId).query(UUID.class).single()).isEqualTo(evidenceId);

            observe(context, scope, originalObservation, "INCORRECT");
            refresh(mvc, scope.user());
            assertThat(count(jdbc, "review_records")).isOne();
            observe(context, scope, originalObservation.plusSeconds(1), "INCORRECT");
            refresh(mvc, scope.user());
            assertThat(count(jdbc, "review_records")).isEqualTo(2);
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("CANCELLED");
        }
    }

    private static org.springframework.context.ConfigurableApplicationContext startApplication() {
        return startApplicationWithFlywayAndArguments(new Class<?>[]{ReviewTestConfiguration.class},
                "--hippocampus.learning.deterministic-pilot=true");
    }

    static OwnershipTestUsers users(ApplicationContext context, String scenario) {
        return OwnershipTestUsers.persistWith(context.getBean(UserRepository.class), scenario);
    }

    static MockMvc mvc(ApplicationContext context) {
        return MockMvcBuilders.webAppContextSetup((WebApplicationContext) context).apply(springSecurity()).build();
    }

    static String refresh(MockMvc mvc, OwnershipTestUser user) throws Exception {
        return mvc.perform(post("/api/reviews/refresh").with(authenticatedAs(user)).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }

    static UUID start(MockMvc mvc, ApplicationContext context, OwnershipTestUser user, UUID reviewId)
            throws Exception {
        var response = mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(user)).with(csrf()))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return UUID.fromString(context.getBean(ObjectMapper.class).readTree(response).path("missionId").stringValue());
    }

    static void lifecycle(MockMvc mvc, Scope scope, UUID missionId, String operation) throws Exception {
        mvc.perform(post("/api/study-missions/{id}/" + operation, missionId)
                .with(authenticatedAs(scope.user())).with(csrf())).andExpect(status().isOk());
    }

    private static org.springframework.test.web.servlet.RequestBuilder continuation(Scope scope, UUID missionId,
            UUID activityId) {
        return post("/api/study-missions/{id}/activities/{activity}/continue", missionId, activityId)
                .with(authenticatedAs(scope.user())).with(csrf());
    }

    static void continueMission(MockMvc mvc, Scope scope, UUID missionId, UUID activityId) throws Exception {
        mvc.perform(continuation(scope, missionId, activityId)).andExpect(status().isNoContent());
    }

    static StudyMission mission(ApplicationContext context, Scope scope, UUID id) {
        return context.getBean(StudyMissionRepository.class).findOwnedById(id, scope.user().userId()).orElseThrow();
    }

    static UUID reviewId(JdbcClient jdbc, Scope scope) {
        return jdbc.sql("SELECT id FROM review_records WHERE user_id = ? AND topic_id = ? AND concept_key = ?")
                .params(scope.user().userId(), scope.topicId(), scope.concept()).query(UUID.class).single();
    }

    static String reviewStatus(JdbcClient jdbc, UUID id) {
        return jdbc.sql("SELECT status FROM review_records WHERE id = ?").param(id).query(String.class).single();
    }

    private static int count(JdbcClient jdbc, String table) {
        return jdbc.sql("SELECT count(*) FROM " + table).query(Integer.class).single();
    }

    @Test
    void applicationReviewContinuesFromCorrectRetrievalThroughTheTargetAssessment() throws Exception {
        try (var context = startApplication()) {
            var jdbc = context.getBean(JdbcClient.class);
            var mvc = mvc(context);
            var scope = topic(jdbc, users(context, "review-application-target").userA(), "Clinical application");
            observe(context, scope, NOW.minusSeconds(2 * DAY), "INCORRECT",
                    LearningActivityType.APPLY, LearningActionType.APPLY);
            source(jdbc, scope.user(), scope.topicId());
            refresh(mvc, scope.user());
            UUID reviewId = reviewId(jdbc, scope);
            UUID missionId = start(mvc, context, scope.user(), reviewId);
            UUID retrievalId = mission(context, scope, missionId).currentActivityId();

            answerCorrectly(mvc, scope, missionId, retrievalId);
            continueMission(mvc, scope, missionId, retrievalId);
            var explanation = mission(context, scope, missionId).activities().getLast();
            assertThat(explanation.representedActionType()).isEqualTo(LearningActionType.UNDERSTAND);
            continueMission(mvc, scope, missionId, explanation.id());
            var check = mission(context, scope, missionId).activities().getLast();
            assertThat(check.representedActionType()).isEqualTo(LearningActionType.UNDERSTANDING_CHECK);
            answerCorrectly(mvc, scope, missionId, check.id());
            continueMission(mvc, scope, missionId, check.id());
            var connection = mission(context, scope, missionId).activities().getLast();
            assertThat(connection.representedActionType()).isEqualTo(LearningActionType.CONNECT);
            answerCorrectly(mvc, scope, missionId, connection.id());
            continueMission(mvc, scope, missionId, connection.id());
            var application = mission(context, scope, missionId).activities().getLast();
            assertThat(application.representedActionType()).isEqualTo(LearningActionType.APPLY);
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            answerCorrectly(mvc, scope, missionId, application.id());
            assertThat(jdbc.sql("SELECT event_type FROM evidence_events WHERE learning_activity_id = ?")
                    .param(application.id()).query(String.class).single()).isEqualTo("APPLICATION_ATTEMPT");
        }
    }

    @Test
    void reloadDiscoversFailedPreparationAndOwnerCanRetryTheSameMissionAfterReadinessReturns() throws Exception {
        try (var context = startApplication()) {
            var jdbc = context.getBean(JdbcClient.class);
            var users = users(context, "review-recovery");
            var scope = topic(jdbc, users.userA(), "Recoverable private review");
            var mvc = mvc(context);
            observe(context, scope, NOW.minusSeconds(2 * DAY), "INCORRECT");
            source(jdbc, scope.user(), scope.topicId());
            refresh(mvc, scope.user());
            UUID reviewId = reviewId(jdbc, scope);
            context.getBean(ReviewTestGeneration.class).failNext.set(true);
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().isInternalServerError());
            UUID missionId = jdbc.sql("SELECT id FROM study_missions WHERE review_record_id = ?")
                    .param(reviewId).query(UUID.class).single();

            mvc.perform(get("/api/reviews/recovery")).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/reviews/recovery").with(authenticatedAs(users.userB())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(users.userB())).with(csrf()))
                    .andExpect(notFoundWithoutForeignData(missionId.toString(), "Recoverable private review"));
            mvc.perform(get("/api/reviews/recovery").with(authenticatedAs(scope.user())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$[0].reviewId").value(reviewId.toString()))
                    .andExpect(jsonPath("$[0].missionId").value(missionId.toString()));

            jdbc.sql("UPDATE chunks SET is_active = false").update();
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("STUDY_MISSION_SOURCE_NOT_FOUND"));
            assertThat(mission(context, scope, missionId).activities()).isEmpty();
            jdbc.sql("UPDATE chunks SET is_active = true").update();
            assertThat(start(mvc, context, scope.user(), reviewId)).isEqualTo(missionId);
            assertThat(mission(context, scope, missionId).activities()).hasSize(1);
            assertThat(count(jdbc, "study_missions")).isEqualTo(2);
            mvc.perform(get("/api/reviews/recovery").with(authenticatedAs(scope.user())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        }
    }

    @Test
    void expiredReviewPausesOnContinueAndSubmissionAndResumesTheSameAssessment() throws Exception {
        try (var context = startApplication()) {
            var jdbc = context.getBean(JdbcClient.class);
            var mvc = mvc(context);
            var clock = context.getBean(ReviewTestClock.class);
            var scope = topic(jdbc, users(context, "review-time-window").userA(), "Application review");
            observe(context, scope, NOW.minusSeconds(2 * DAY), "INCORRECT",
                    LearningActivityType.APPLY, LearningActionType.APPLY);
            source(jdbc, scope.user(), scope.topicId());
            refresh(mvc, scope.user());
            UUID reviewId = reviewId(jdbc, scope);
            UUID missionId = start(mvc, context, scope.user(), reviewId);
            UUID retrievalId = mission(context, scope, missionId).currentActivityId();
            answerCorrectly(mvc, scope, missionId, retrievalId);

            Instant firstResume = NOW.plusSeconds(30 * 60);
            clock.set(firstResume);
            continueMission(mvc, scope, missionId, retrievalId);
            var paused = mission(context, scope, missionId);
            assertThat(paused.status()).isEqualTo(StudyMissionStatus.PAUSED);
            assertThat(paused.currentActivityId()).isEqualTo(retrievalId);
            assertThat(paused.activities()).hasSize(1);
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            assertThat(count(jdbc, "evidence_events")).isEqualTo(2);

            lifecycle(mvc, scope, missionId, "resume");
            continueMission(mvc, scope, missionId, retrievalId);
            var explanation = mission(context, scope, missionId).activities().getLast();
            assertThat(explanation.representedActionType()).isEqualTo(LearningActionType.UNDERSTAND);
            continueMission(mvc, scope, missionId, explanation.id());
            var check = mission(context, scope, missionId).activities().getLast();
            assertThat(check.representedActionType()).isEqualTo(LearningActionType.UNDERSTANDING_CHECK);

            clock.set(firstResume.plusSeconds(30 * 60));
            answerCorrectly(mvc, scope, missionId, check.id());
            assertThat(mission(context, scope, missionId).status()).isEqualTo(StudyMissionStatus.PAUSED);
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("IN_PROGRESS");
            assertThat(count(jdbc, "evidence_events")).isEqualTo(3);

            mvc.perform(post("/api/study-missions/{id}/resume", missionId)
                            .with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.startedAt").value(NOW.toString()));
            continueMission(mvc, scope, missionId, check.id());
            assertThat(mission(context, scope, missionId).activities().getLast().representedActionType())
                    .isEqualTo(LearningActionType.CONNECT);
            assertThat(count(jdbc, "study_missions")).isEqualTo(2);
            assertThat(count(jdbc, "evidence_events")).isEqualTo(3);
        }
    }

    @Test
    void visualIdentificationReviewIsExplicitlyUnsupportedAndCannotStartTextRetrieval() throws Exception {
        try (var context = startApplication()) {
            var jdbc = context.getBean(JdbcClient.class);
            var mvc = mvc(context);
            var scope = topic(jdbc, users(context, "visual-review-limit").userA(), "Image anatomy");
            UUID evidenceId = observe(context, scope, NOW.minusSeconds(2 * DAY), "INCORRECT",
                    LearningActivityType.VISUAL, LearningActionType.RETRIEVE);
            source(jdbc, scope.user(), scope.topicId());
            refresh(mvc, scope.user());
            UUID reviewId = reviewId(jdbc, scope);
            mvc.perform(get("/api/reviews").with(authenticatedAs(scope.user())))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$[0].startUnavailableReason").value("REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED"));
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scope.user())).with(csrf()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED"));
            assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("AVAILABLE");
            assertThat(count(jdbc, "study_missions")).isOne();
            assertThat(count(jdbc, "evidence_events")).isOne();
            assertThat(jdbc.sql("SELECT evidence_event_id FROM review_evidence_links WHERE review_record_id = ?")
                    .param(reviewId).query(UUID.class).single()).isEqualTo(evidenceId);
        }
    }

    private static void answerCorrectly(MockMvc mvc, Scope scope, UUID missionId, UUID activityId) throws Exception {
        mvc.perform(post("/api/study-missions/{id}/activities/{activity}/responses", missionId, activityId)
                        .with(authenticatedAs(scope.user())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"selectedOption\":\"A\"}"))
                .andExpect(status().isOk());
    }

    static Scope topic(JdbcClient jdbc, OwnershipTestUser user, String name) {
        UUID subject = UUID.randomUUID();
        UUID topic = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO subjects (id, user_id, name, status, created_at, updated_at)
                VALUES (?, ?, ?, 'ACTIVE', now(), now())
                """).params(subject, user.userId(), name).update();
        jdbc.sql("""
                INSERT INTO topics (id, subject_id, name, status, created_at, updated_at)
                VALUES (?, ?, ?, 'ACTIVE', now(), now())
                """).params(topic, subject, name).update();
        return new Scope(user, topic, null, "topic:" + topic);
    }

    static Scope subtopic(JdbcClient jdbc, Scope topic, String name, String concept) {
        UUID subtopic = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO subtopics (id, topic_id, name, status, created_at, updated_at)
                VALUES (?, ?, ?, 'ACTIVE', now(), now())
                """).params(subtopic, topic.topicId(), name).update();
        return new Scope(topic.user(), topic.topicId(), subtopic, concept);
    }

    private static UUID observe(ApplicationContext context, Scope scope, Instant at, String outcome) {
        return observe(context, scope, at, outcome, LearningActivityType.RETRIEVE, LearningActionType.RETRIEVE);
    }

    static UUID observe(ApplicationContext context, Scope scope, Instant at, String outcome,
            LearningActivityType activityType, LearningActionType action) {
        UUID owner = scope.user().userId();
        UUID missionId = UUID.randomUUID();
        UUID attemptId = UUID.randomUUID();
        Instant startedAt = at.minusSeconds(10);
        var objective = new LearningObjective(UUID.randomUUID(), "Practice " + scope.concept(), scope.concept(),
                scope.concept(), 1, LearningObjectiveStatus.ACTIVE, startedAt);
        var activity = new LearningActivity(UUID.randomUUID(), objective.id(), activityType,
                action, null, null, "PENDING", LearningDifficulty.FOUNDATIONAL,
                1, null, false, null, null, startedAt, Set.of());
        var original = new StudyMission(missionId, owner, scope.topicId(), scope.subtopicId(), StudyMissionStatus.ACTIVE,
                LearningStage.RETRIEVAL, StudyMissionGroundingMode.GENERAL_KNOWLEDGE, 30,
                startedAt, null, null, activity.id(), List.of(), List.of(objective), List.of(activity), startedAt, startedAt);
        context.getBean(StudyMissionRepository.class).save(original);
        context.getBean(PersistActivityResponse.class).persist(new PersistActivityResponse.Command(missionId, owner,
                new PersistActivityResponse.Snapshot(startedAt, activity.id(), activity.status(), null, 0, 0),
                new StudentAttempt(attemptId, owner, activity.id(), 1, "A", null, at, outcome, null, outcome, at),
                LearningStage.RETRIEVAL, false, at));
        return context.getBean(JdbcClient.class).sql("SELECT id FROM evidence_events WHERE student_attempt_id = ?")
                .param(attemptId).query(UUID.class).single();
    }

    private static UUID insertUnsupportedReview(JdbcClient jdbc, Scope scope, UUID mismatchedEvent) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO review_records (id, user_id, topic_id, subtopic_id, concept_key,
                                            status, priority, reason_code, eligible_at, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, 'AVAILABLE', 'HIGH', 'RECENT_INCORRECT', ?, now(), now())
                """).params(id, scope.user().userId(), scope.topicId(), scope.subtopicId(), scope.concept(),
                NOW.atOffset(ZoneOffset.UTC)).update();
        if (mismatchedEvent != null) {
            jdbc.sql("""
                    INSERT INTO review_evidence_links (review_record_id, evidence_event_id, user_id, topic_id)
                    VALUES (?, ?, ?, ?)
                    """).params(id, mismatchedEvent, scope.user().userId(), scope.topicId()).update();
        }
        return id;
    }

    static UUID source(JdbcClient jdbc, OwnershipTestUser owner, UUID topic) {
        UUID material = UUID.randomUUID();
        UUID version = UUID.randomUUID();
        UUID source = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO materials (id, user_id, title, material_type, status, created_at, updated_at)
                VALUES (?, ?, 'Review source', 'PDF', 'READY', now(), now())
                """).params(material, owner.userId()).update();
        jdbc.sql("""
                INSERT INTO material_versions (id, material_id, version_number, processing_status, created_at)
                VALUES (?, ?, 1, 'READY', now())
                """).params(version, material).update();
        jdbc.sql("UPDATE materials SET active_version_id = ? WHERE id = ?").params(version, material).update();
        jdbc.sql("""
                INSERT INTO chunks (id, material_version_id, chunk_index, content,
                                    content_type, extraction_method, quality, is_active, created_at)
                VALUES (?, ?, 1, 'Grounded source content', 'TEXT', 'NATIVE', 'STRONG', true, now())
                """).params(UUID.randomUUID(), version).update();
        jdbc.sql("""
                INSERT INTO material_topic_links (id, topic_id, material_id, link_origin, status, created_at, updated_at)
                VALUES (?, ?, ?, 'USER_SELECTED', 'ACTIVE', now(), now())
                """).params(UUID.randomUUID(), topic, material).update();
        jdbc.sql("""
                INSERT INTO source_references (id, material_id, material_version_id, page_number, display_label, created_at)
                VALUES (?, ?, ?, 1, 'Review source p. 1', now())
                """).params(source, material, version).update();
        return source;
    }

    @SafeVarargs
    private static <T> List<T> together(Callable<T>... calls) throws Exception {
        var barrier = new CyclicBarrier(calls.length);
        try (var threads = Executors.newFixedThreadPool(calls.length)) {
            var futures = java.util.Arrays.stream(calls).map(call -> threads.submit(() -> {
                barrier.await(10, TimeUnit.SECONDS);
                return call.call();
            })).toList();
            var results = new java.util.ArrayList<T>();
            for (var future : futures) {
                results.add(future.get(30, TimeUnit.SECONDS));
            }
            return results;
        }
    }

    record Scope(OwnershipTestUser user, UUID topicId, UUID subtopicId, String concept) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class ReviewTestConfiguration {
        @Bean
        ReviewTestClock reviewTestClock() {
            return new ReviewTestClock();
        }

        @Bean
        ActivityEvidencePort reviewEvidence(JdbcClient jdbc) {
            return request -> new ActivityEvidencePort.Evidence(request.materialScopes().stream()
                    .flatMap(scope -> jdbc.sql("""
                            SELECT r.id FROM source_references r
                            JOIN materials m ON m.id=r.material_id AND m.active_version_id=r.material_version_id
                            WHERE m.user_id=? AND r.material_id=? AND r.material_version_id=?
                              AND (CAST(? AS uuid) IS NULL OR r.document_node_id=?)
                            """).params(request.userId(), scope.materialId(), scope.materialVersionId(),
                                    scope.documentNodeId(), scope.documentNodeId()).query(UUID.class).list().stream())
                    .collect(java.util.stream.Collectors.toUnmodifiableSet()));
        }

        @Bean
        ReviewTestGeneration reviewGeneration() {
            return new ReviewTestGeneration();
        }
    }

    static final class ReviewTestGeneration implements ActivityAiTaskPort {
        private final java.util.concurrent.atomic.AtomicBoolean failNext = new java.util.concurrent.atomic.AtomicBoolean();

        void failNextPreparation() {
            failNext.set(true);
        }

        @Override
        public ValidatedContent execute(Request request) {
            assertThat(org.springframework.transaction.support.TransactionSynchronizationManager
                    .isActualTransactionActive()).isFalse();
            if (failNext.getAndSet(false)) {
                throw new IllegalStateException("Initial generation failed in the test fixture.");
            }
            if (request.actionType() == LearningActionType.UNDERSTAND) {
                return new ValidatedContent("EXPLANATION", "EXPLANATION", "Source explanation", """
                        {"concept":"Review concept","explanation":"Source explanation",
                         "keyPoints":["Use the source to support a decision."],"prerequisitesUsed":[],
                         "sourceReferences":[],"supplementalKnowledgeUsed":false,"limitations":[]}
                        """,
                        request.groundingMode().name(), "SOURCE_GROUNDED_GENERATED", "EXPLANATION_V1",
                        "1", "GEMINI", "fixture", null, ValidationStatus.VALIDATED, true);
            }
            return new ValidatedContent("QUESTION", "QUESTION_GENERATION", "What did the source establish?", """
                    {"activityType":"MCQ","question":"What did the source establish?","expectedAnswer":"First",
                     "concept":"Review concept","learningObjective":"Use the source", "correctOption":"A",
                     "options":[{"id":"A","text":"First"},{"id":"B","text":"Second"}],
                     "difficulty":"FOUNDATIONAL","explanation":"The source supports the first answer.",
                     "sourceReferences":[],"limitations":[]}
                    """, request.groundingMode().name(), "SOURCE_GROUNDED_GENERATED", "QUESTION_GENERATION_V2",
                    "2", "GEMINI", "fixture", null, ActivityAiTaskPort.ValidationStatus.VALIDATED, true);
        }
    }

    static final class ReviewTestClock extends Clock {
        private final AtomicReference<Instant> current = new AtomicReference<>(NOW);

        void set(Instant instant) { current.set(instant); }
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return Clock.fixed(instant(), zone); }
        @Override public Instant instant() { return current.get(); }
    }
}
