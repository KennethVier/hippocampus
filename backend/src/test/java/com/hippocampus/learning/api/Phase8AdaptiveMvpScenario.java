package com.hippocampus.learning.api;

import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.continueMission;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.mission;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.refresh;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.reviewStatus;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.source;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.topic;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.users;
import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.hippocampus.identity.infrastructure.security.HippocampusPrincipal;
import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.ReviewTestClock;
import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.Scope;
import com.hippocampus.learning.application.MaterializeLearningActivityUseCase;
import com.hippocampus.learning.application.StartStudyMissionUseCase;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivity;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.learning.domain.StudyMissionStatus;
import com.hippocampus.progress.domain.EvidenceDimension;
import com.hippocampus.progress.domain.EvidenceState;
import com.hippocampus.progress.domain.LearningEvidence;
import com.hippocampus.progress.port.LearningEvidenceReader;
import com.hippocampus.testing.security.OwnershipTestUser;

record Phase8AdaptiveMvpScenario(ApplicationContext context, MockMvc mvc, JdbcClient jdbc, Scope scope,
        OwnershipTestUser other, UUID materialId, UUID sourceId, UUID initialId, UUID reviewId) {

    static final String TOPIC_NAME = "Private application practice";

    static Phase8AdaptiveMvpScenario prepare(ApplicationContext context) throws Exception {
        var mvc = ReviewQueuePostgresIntegrationTests.mvc(context);
        var jdbc = context.getBean(JdbcClient.class);
        var students = users(context, "adaptive-mvp");
        var scope = topic(jdbc, students.userA(), TOPIC_NAME);
        UUID sourceId = source(jdbc, scope.user(), scope.topicId());
        UUID materialId = jdbc.sql("SELECT material_id FROM source_references WHERE id = ?")
                .param(sourceId).query(UUID.class).single();
        var clock = context.getBean(ReviewTestClock.class);

        var initial = startMission(context, scope, materialId, 30);
        assertThat(initial.firstAction().actionType()).isEqualTo(LearningActionType.UNDERSTAND);
        UUID initialId = initial.mission().id();
        materialize(context, scope, initial);
        mvc.perform(get("/api/study-missions/{id}", initialId).with(authenticatedAs(scope.user())))
                .andExpect(status().isOk()).andExpect(jsonPath("$.currentActivity.type").value("EXPLANATION"))
                .andExpect(jsonPath("$.currentActivity.sources[0].sourceReferenceId").value(sourceId.toString()));
        continueMission(mvc, scope, initialId, current(context, scope, initialId, LearningActionType.UNDERSTAND).id());
        assertThat(evidence(context, scope)).isEmpty();
        for (var action : List.of(LearningActionType.UNDERSTANDING_CHECK, LearningActionType.RETRIEVE,
                LearningActionType.CONNECT)) {
            var activity = current(context, scope, initialId, action);
            answer(mvc, scope, initialId, activity, "A", "CORRECT");
            continueMission(mvc, scope, initialId, activity.id());
        }

        var application = current(context, scope, initialId, LearningActionType.APPLY);
        var missionBeforeRejection = mission(context, scope, initialId);
        var evidenceBeforeRejection = evidence(context, scope);
        UUID ownerId = scope.user().userId();
        int attemptsBeforeRejection = jdbc.sql("SELECT count(*) FROM student_attempts WHERE user_id = ?")
                .param(ownerId).query(Integer.class).single();
        int eventsBeforeRejection = jdbc.sql("SELECT count(*) FROM evidence_events WHERE user_id = ?")
                .param(ownerId).query(Integer.class).single();

        mvc.perform(response(scope, initialId, application.id(), "invalid"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("ACTIVITY_RESPONSE_INVALID_RESPONSE"))
                .andExpect(jsonPath("$.message").value("This activity requires a supported multiple-choice answer."));
        assertThat(jdbc.sql("SELECT count(*) FROM student_attempts WHERE user_id = ?")
                .param(ownerId).query(Integer.class).single()).isEqualTo(attemptsBeforeRejection);
        assertThat(jdbc.sql("SELECT count(*) FROM evidence_events WHERE user_id = ?")
                .param(ownerId).query(Integer.class).single()).isEqualTo(eventsBeforeRejection);
        assertThat(evidence(context, scope)).hasSize(3)
                .containsExactlyInAnyOrderElementsOf(evidenceBeforeRejection);
        assertThat(mission(context, scope, initialId)).isEqualTo(missionBeforeRejection);
        Instant missedAt = clock.instant();
        mvc.perform(get("/api/study-missions/{id}", initialId).with(authenticatedAs(scope.user())))
                .andExpect(jsonPath("$.currentActivity.recordedAnswer").doesNotExist());
        answer(mvc, scope, initialId, application, "B", "INCORRECT");
        mvc.perform(get("/api/study-missions/{id}", initialId).with(authenticatedAs(scope.user())))
                .andExpect(jsonPath("$.currentActivity.recordedAnswer.optionId").value("B"))
                .andExpect(jsonPath("$.currentActivity.recordedAnswer.outcome").value("INCORRECT"))
                .andExpect(jsonPath("$.currentActivity.recordedAnswer.feedback").value("The source supports the first answer."));
        mvc.perform(response(scope, initialId, application.id(), "B")).andExpect(status().isConflict());
        var weak = evidence(context, scope).stream()
                .filter(row -> row.projectionKey().dimension() == EvidenceDimension.APPLICATION).findFirst().orElseThrow();
        assertThat(weak.state()).isEqualTo(EvidenceState.INSUFFICIENT_EVIDENCE);
        assertThat(weak.supportingEventCount()).isOne();
        assertThat(weak.lastObservedAt()).isEqualTo(missedAt);

        var practice = startMission(context, scope, materialId, 30);
        assertThat(practice.firstAction().actionType()).isEqualTo(LearningActionType.APPLY);

        // The normal time policy selects a short retrieval activity. Its authentic miss gives
        // the subsequent review's opening retrieval an observable effect on a later decision.
        clock.set(missedAt.plusSeconds(1));
        var shortSession = startMission(context, scope, materialId, 6);
        assertThat(shortSession.firstAction().actionType()).isEqualTo(LearningActionType.RETRIEVE);
        materialize(context, scope, shortSession);
        var shortId = shortSession.mission().id();
        answer(mvc, scope, shortId, current(context, scope, shortId, LearningActionType.RETRIEVE), "B", "INCORRECT");
        assertThat(startMission(context, scope, materialId, 30).firstAction().actionType())
                .isEqualTo(LearningActionType.RETRIEVE);

        // Advance to the persisted eligibility calculated by the application, with a local
        // assertion of the accepted one-day RECENT_INCORRECT policy.
        refresh(mvc, scope.user());
        UUID review = ReviewQueuePostgresIntegrationTests.reviewId(jdbc, scope);
        Instant eligibleAt = jdbc.sql("SELECT eligible_at FROM review_records WHERE id = ?")
                .param(review).query(java.time.OffsetDateTime.class).single().toInstant();
        assertThat(eligibleAt).isEqualTo(missedAt.plus(Duration.ofDays(1)));
        clock.set(eligibleAt.minusNanos(1_000));
        assertThat(refresh(mvc, scope.user())).isEqualTo("[]");
        clock.set(eligibleAt);
        assertThat(refresh(mvc, scope.user())).contains(review.toString(), "RECENT_INCORRECT");
        assertThat(jdbc.sql("""
                SELECT e.outcome
                FROM review_evidence_links l
                JOIN evidence_events e ON e.id = l.evidence_event_id
                JOIN student_attempts a ON a.id = e.student_attempt_id
                JOIN learning_activities activity ON activity.id = a.learning_activity_id
                WHERE l.review_record_id = ? AND e.user_id = ? AND activity.study_mission_id = ?
                    AND e.event_type = 'APPLICATION_ATTEMPT' AND a.evaluation_status = e.outcome
                """).params(review, scope.user().userId(), initialId).query(String.class).list())
                .containsExactly("INCORRECT");
        return new Phase8AdaptiveMvpScenario(context, mvc, jdbc, scope, students.userB(),
                materialId, sourceId, initialId, review);
    }

    void assertCompletedAndAdapted() throws Exception {
        UUID reviewMission = jdbc.sql("SELECT id FROM study_missions WHERE review_record_id = ?")
                .param(reviewId).query(UUID.class).single();
        assertThat(reviewMission).isNotEqualTo(initialId);
        assertThat(reviewStatus(jdbc, reviewId)).isEqualTo("COMPLETED");
        var completed = mission(context, scope, reviewMission);
        assertThat(completed.status()).isEqualTo(StudyMissionStatus.COMPLETED);
        assertThat(completed.reviewRecordId()).isEqualTo(reviewId);
        assertThat(completed.activities()).filteredOn(activity ->
                activity.representedActionType() == LearningActionType.APPLY).singleElement().satisfies(activity -> {
                    assertThat(activity.sourceReferenceIds()).containsExactly(sourceId);
                    assertThat(jdbc.sql("""
                            SELECT e.outcome FROM evidence_events e
                            JOIN student_attempts a ON a.id = e.student_attempt_id
                            WHERE e.learning_activity_id = ? AND e.user_id = ? AND e.topic_id = ?
                                AND e.subtopic_id IS NULL AND e.concept_key = ?
                                AND e.event_type = 'APPLICATION_ATTEMPT' AND a.evaluation_status = e.outcome
                            """).params(activity.id(), scope.user().userId(), scope.topicId(), scope.concept())
                            .query(String.class).list()).containsExactly("CORRECT");
                });
        assertThat(evidence(context, scope)).hasSize(4)
                .noneMatch(row -> row.projectionKey().dimension() == EvidenceDimension.REVIEW_RETENTION);
        var application = evidence(context, scope).stream()
                .filter(row -> row.projectionKey().dimension() == EvidenceDimension.APPLICATION)
                .findFirst().orElseThrow();
        assertThat(application.state()).isEqualTo(EvidenceState.DEVELOPING);
        assertThat(application.supportingEventCount()).isEqualTo(2);
        var later = startMission(context, scope, materialId, 30);
        assertThat(later.firstAction().actionType()).isEqualTo(LearningActionType.APPLY);
        assertThat(later.mission().activities()).isEmpty();
        assertThat(later.mission().status()).isEqualTo(StudyMissionStatus.ACTIVE);

        var clock = context.getBean(ReviewTestClock.class);
        clock.set(clock.instant().plusSeconds(1));
        materialize(context, scope, later);
        UUID laterId = later.mission().id();
        var firstApplication = current(context, scope, laterId, LearningActionType.APPLY);
        answer(mvc, scope, laterId, firstApplication, "B", "INCORRECT");
        continueMission(mvc, scope, laterId, firstApplication.id());
        var retry = current(context, scope, laterId, LearningActionType.APPLY);
        assertThat(retry.id()).isNotEqualTo(firstApplication.id());
        assertThat(retry.generatedArtifactId()).isEqualTo(firstApplication.generatedArtifactId());
        assertThat(mission(context, scope, laterId).status()).isEqualTo(StudyMissionStatus.ACTIVE);
    }

    static StartStudyMissionUseCase.Result startMission(ApplicationContext context, Scope scope,
            UUID materialId, int minutes) {
        return as(scope.user(), () -> context.getBean(StartStudyMissionUseCase.class).execute(
                new StartStudyMissionUseCase.Command(scope.topicId(), scope.subtopicId(), "Use the source",
                        minutes, StudyMissionGroundingMode.STRICT_SOURCE,
                        List.of(new StartStudyMissionUseCase.SelectedSourceScope(materialId, null)))));
    }

    private static void materialize(ApplicationContext context, Scope scope, StartStudyMissionUseCase.Result started) {
        as(scope.user(), () -> context.getBean(MaterializeLearningActivityUseCase.class).execute(
                new MaterializeLearningActivityUseCase.Command(started.mission().id(), started.firstAction())));
    }

    static LearningActivity current(ApplicationContext context, Scope scope, UUID missionId, LearningActionType expected) {
        var activity = mission(context, scope, missionId).activities().getLast();
        assertThat(activity.representedActionType()).isEqualTo(expected);
        return activity;
    }

    static void answer(MockMvc mvc, Scope scope, UUID missionId, LearningActivity activity,
            String option, String outcome) throws Exception {
        mvc.perform(response(scope, missionId, activity.id(), option)).andExpect(status().isOk())
                .andExpect(jsonPath("$.outcome").value(outcome));
    }

    private static MockHttpServletRequestBuilder response(Scope scope, UUID missionId, UUID activityId, String option) {
        return post("/api/study-missions/{id}/activities/{activity}/responses", missionId, activityId)
                .with(authenticatedAs(scope.user())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("{\"selectedOption\":\"" + option + "\"}");
    }

    private static List<LearningEvidence> evidence(ApplicationContext context, Scope scope) {
        return context.getBean(LearningEvidenceReader.class)
                .findOwnedTarget(scope.user().userId(), scope.topicId(), scope.subtopicId(), scope.concept());
    }

    private static <T> T as(OwnershipTestUser user, Supplier<T> operation) {
        var previous = SecurityContextHolder.getContext();
        var authenticated = SecurityContextHolder.createEmptyContext();
        authenticated.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                new HippocampusPrincipal(user.userId(), user.email()), null, List.of()));
        SecurityContextHolder.setContext(authenticated);
        try {
            return operation.get();
        } finally {
            SecurityContextHolder.setContext(previous);
        }
    }
}
