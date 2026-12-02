package com.hippocampus.learning.api;

import static com.hippocampus.learning.api.Phase8AdaptiveMvpScenario.answer;
import static com.hippocampus.learning.api.Phase8AdaptiveMvpScenario.current;
import static com.hippocampus.learning.api.Phase8AdaptiveMvpScenario.startMission;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.continueMission;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.lifecycle;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.observe;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.reviewStatus;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.source;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.start;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.subtopic;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.topic;
import static com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.users;
import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.ReviewTestClock;
import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.ReviewTestConfiguration;
import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.Scope;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivityType;
import com.hippocampus.testing.PostgresIntegrationTestSupport;

class Phase8AdaptiveMvpPostgresIntegrationTests extends PostgresIntegrationTestSupport {

    @Test
    void authenticApplicationMissLeadsToCorrectiveReviewAndChangesTheLaterEngineDecision() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{ReviewTestConfiguration.class},
                "--hippocampus.learning.deterministic-pilot=true")) {
            var scenario = Phase8AdaptiveMvpScenario.prepare(context);
            var mvc = scenario.mvc();
            var scope = scenario.scope();
            var reviewId = scenario.reviewId();
            mvc.perform(get("/api/reviews")).andExpect(status().isUnauthorized());
            mvc.perform(get("/api/reviews").with(authenticatedAs(scenario.other())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scenario.other())).with(csrf()))
                    .andExpect(status().isNotFound());
            mvc.perform(post("/api/reviews/{id}/start", reviewId).with(authenticatedAs(scope.user())))
                    .andExpect(status().isForbidden());

            UUID missionId = start(mvc, context, scope.user(), reviewId);
            mvc.perform(get("/api/study-missions/{id}", missionId).with(authenticatedAs(scenario.other())))
                    .andExpect(status().isNotFound());
            lifecycle(mvc, scope, missionId, "pause");
            assertThat(reviewStatus(scenario.jdbc(), reviewId)).isEqualTo("IN_PROGRESS");
            lifecycle(mvc, scope, missionId, "resume");
            assertThat(start(mvc, context, scope.user(), reviewId)).isEqualTo(missionId);
            var retrieval = current(context, scope, missionId, LearningActionType.RETRIEVE);
            answer(mvc, scope, missionId, retrieval, "A", "CORRECT");
            continueMission(mvc, scope, missionId, retrieval.id());
            var explanation = current(context, scope, missionId, LearningActionType.UNDERSTAND);
            continueMission(mvc, scope, missionId, explanation.id());
            for (var action : List.of(LearningActionType.UNDERSTANDING_CHECK, LearningActionType.CONNECT,
                    LearningActionType.APPLY)) {
                var activity = current(context, scope, missionId, action);
                answer(mvc, scope, missionId, activity, "A", "CORRECT");
                continueMission(mvc, scope, missionId, activity.id());
            }
            var feedback = current(context, scope, missionId, LearningActionType.FEEDBACK);
            continueMission(mvc, scope, missionId, feedback.id());
            var reflection = current(context, scope, missionId, LearningActionType.REFLECT);
            continueMission(mvc, scope, missionId, reflection.id());
            mvc.perform(get("/api/study-missions/{id}", missionId).with(authenticatedAs(scope.user())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.reviewMission").value(true))
                    .andExpect(jsonPath("$.status").value("COMPLETED"));
            scenario.assertCompletedAndAdapted();
        }
    }

    @Test
    void learningDecisionsIgnoreEvidenceForAnotherTopicConceptSubtopicAndStudent() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{ReviewTestConfiguration.class},
                "--hippocampus.learning.deterministic-pilot=true")) {
            var jdbc = context.getBean(JdbcClient.class);
            var users = users(context, "adaptive-isolation");
            var studied = topic(jdbc, users.userA(), "Studied topic");
            var otherTopic = topic(jdbc, users.userA(), "Another topic");
            var foreign = topic(jdbc, users.userB(), "Another student's topic");
            var sub = subtopic(jdbc, studied, "One subtopic", studied.concept());
            var otherConcept = new Scope(studied.user(), studied.topicId(), null, "Different concept");
            var at = context.getBean(ReviewTestClock.class).instant().minusSeconds(1);
            for (var target : List.of(new Scope(otherTopic.user(), otherTopic.topicId(), null, studied.concept()),
                    new Scope(foreign.user(), foreign.topicId(), null, studied.concept()), sub, otherConcept)) {
                observe(context, target, at, "CORRECT", LearningActivityType.RETRIEVE,
                        LearningActionType.UNDERSTANDING_CHECK);
            }
            UUID source = source(jdbc, studied.user(), studied.topicId());
            UUID materialId = jdbc.sql("SELECT material_id FROM source_references WHERE id = ?")
                    .param(source).query(UUID.class).single();
            assertThat(startMission(context, studied, materialId, 30).firstAction().actionType())
                    .isEqualTo(LearningActionType.UNDERSTAND);
        }
    }
}
