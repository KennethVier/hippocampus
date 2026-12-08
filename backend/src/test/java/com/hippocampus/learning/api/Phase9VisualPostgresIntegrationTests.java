package com.hippocampus.learning.api;

import com.hippocampus.learning.port.StudyMissionSourceCatalog;
import java.nio.file.Files;
import java.util.List;

import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.hippocampus.testing.PostgresIntegrationTestSupport;

class Phase9VisualPostgresIntegrationTests extends PostgresIntegrationTestSupport {
    @TempDir Path storage;

    @Test
    void authorizedIdentificationProducesSeparateDurableEvidenceAndRechecksTheBoundSource() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true")) {
            var s = Phase9Scenario.create(context);
            UUID material = s.existingAtlas();
            var mission = s.start(material);
            var activity = s.reachFigure(mission);
            String base = s.path(mission,activity);
            String figure = base + "/figures/" + activity.at("/content/sourceReferenceId").stringValue();
            var response = s.mvc().perform(get(figure).with(authenticatedAs(s.scope().user())))
                    .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store"))
                    .andReturn().getResponse();
            Phase9Scenario.assertOriginalPixels(response.getContentAsByteArray(), "tricuspid");
            s.mvc().perform(get(figure).with(authenticatedAs(s.other()))).andExpect(status().isNotFound());
            s.mvc().perform(get(base + "/figures/" + UUID.randomUUID()).with(authenticatedAs(s.scope().user())))
                    .andExpect(status().isNotFound());
            var version = s.jdbc().sql("SELECT active_version_id FROM materials WHERE id=?").param(material).query(UUID.class).single();
            var foreignScope = ReviewQueuePostgresIntegrationTests.topic(s.jdbc(), s.other(), "Other source");
            var foreign = ReviewQueuePostgresIntegrationTests.source(s.jdbc(), s.other(), foreignScope.topicId());
            s.mvc().perform(get(base + "/figures/" + foreign).with(authenticatedAs(s.scope().user())))
                    .andExpect(status().isNotFound());
            var node = UUID.randomUUID();
            s.jdbc().sql("INSERT INTO document_nodes(id,material_version_id,node_type,detection_origin,created_at) VALUES (?,?,'SECTION','NATIVE',now())")
                    .params(node,version).update();
            s.jdbc().sql("UPDATE mission_materials SET document_node_id=? WHERE study_mission_id=?").params(node,mission).update();
            s.mvc().perform(get(figure).with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
            s.jdbc().sql("UPDATE mission_materials SET document_node_id=NULL WHERE study_mission_id=?").param(mission).update();
            var key = s.jdbc().sql("SELECT storage_key FROM visual_assets WHERE material_version_id=? AND page_number=1")
                    .param(version).query(String.class).single();
            var binary = storage.resolve(key);
            var bytes = Files.readAllBytes(binary);
            Files.write(binary, Files.readAllBytes(Phase9Scenario.ATLAS.resolve("mitral.png")));
            s.mvc().perform(get(figure).with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
            assertThat(s.activity(mission).at("/content/limitation").stringValue()).contains("figure is unavailable");
            Files.write(binary, bytes);
            assertThat(s.activity(mission).at("/content/sourceReferenceId")).isEqualTo(activity.at("/content/sourceReferenceId"));
            var original = s.jdbc().sql("SELECT content_hash FROM visual_assets WHERE material_version_id=? AND page_number=1")
                    .param(version).query(String.class).single();
            s.jdbc().sql("UPDATE visual_assets SET content_hash='invalid' WHERE material_version_id=? AND page_number=1").param(version).update();
            s.mvc().perform(get(figure).with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
            s.mvc().perform(post(base + "/responses").with(authenticatedAs(s.scope().user())).with(csrf())
                    .contentType("application/json").content("{\"selectedOption\":\"A\"}")).andExpect(status().isUnprocessableContent());
            s.jdbc().sql("UPDATE visual_assets SET content_hash=? WHERE material_version_id=? AND page_number=1").params(original,version).update();
            s.jdbc().sql("UPDATE materials SET active_version_id=NULL WHERE id=?").param(material).update();
            s.mvc().perform(get(figure).with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
            s.jdbc().sql("UPDATE materials SET active_version_id=? WHERE id=?").params(version,material).update();
            s.jdbc().sql("UPDATE materials SET status='DELETED' WHERE id=?").param(material).update();
            s.mvc().perform(get(figure).with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
            s.jdbc().sql("UPDATE materials SET status='READY' WHERE id=?").param(material).update();
            s.mvc().perform(post(base + "/responses").with(authenticatedAs(s.scope().user())).with(csrf())
                    .contentType("application/json").content("{\"selectedOption\":\"Z\"}"))
                    .andExpect(status().is4xxClientError());
            assertThat(s.jdbc().sql("SELECT count(*) FROM student_attempts WHERE learning_activity_id=?")
                    .param(UUID.fromString(activity.path("id").stringValue())).query(Integer.class).single()).isZero();
            s.answer(mission,activity,"B","INCORRECT");
            s.advance(mission,activity);
            var retry = s.activity(mission);
            assertThat(retry.path("id")).isNotEqualTo(activity.path("id"));
            s.mvc().perform(get(figure).with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
            s.answer(mission,retry,"A","CORRECT");
            s.assertEvidence();
            var nextMissionId = s.start(material);
            var nextMission = context.getBean(com.hippocampus.learning.port.StudyMissionRepository.class)
                    .findOwnedById(nextMissionId, s.scope().user().userId()).orElseThrow();
            var state = context.getBean(com.hippocampus.learning.application.StudyMissionLearningStateAssembler.class)
                    .assembleFromPersistedAttempts(nextMission, nextMission.activities().getFirst(), java.util.Map.of(),
                            java.time.Instant.now());
            assertThat(state.evidence().historicalDimensions().keySet()).containsExactlyInAnyOrder(
                    com.hippocampus.learning.domain.EvidenceDimension.UNDERSTANDING,
                    com.hippocampus.learning.domain.EvidenceDimension.VISUAL_IDENTIFICATION);
            s.advance(mission,retry);
            assertThat(s.activity(mission).path("type").stringValue()).isEqualTo("RETRIEVAL"); // private-MVP connection MCQ
            assertThat(s.jdbc().sql("SELECT represented_action_type FROM learning_activities WHERE id=?")
                    .param(UUID.fromString(s.activity(mission).path("id").stringValue())).query(String.class).single()).isEqualTo("CONNECT");
            var connection = s.activity(mission);
            s.answer(mission, connection, "A", "CORRECT");
            s.advance(mission, connection);
            var application = s.activity(mission);
            s.answer(mission, application, "A", "CORRECT");
            s.advance(mission, application);
            for (var expected : List.of("FEEDBACK", "REFLECTION")) {
                var closing = s.activity(mission);
                assertThat(closing.path("type").stringValue()).isEqualTo(expected);
                s.advance(mission, closing);
            }
            s.mvc().perform(get("/api/study-missions/{id}", mission).with(authenticatedAs(s.scope().user())))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("COMPLETED"));
        }
    }

    @Test
    void checksSourceCapabilityAndTargetRelevanceAgainAtContinuation() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true")) {
            var s = Phase9Scenario.create(context);
            var material = s.existingAtlas();
            var mission = s.start(material);
            s.advance(mission, s.activity(mission));
            var check = s.activity(mission);
            s.answer(mission, check, "A", "CORRECT");
            var catalog = context.getBean(StudyMissionSourceCatalog.class);
            for (String status : List.of("SUPPORTED", "LIMITED", "UNASSESSED", "UNSUPPORTED")) {
                s.jdbc().sql("UPDATE visual_assets SET interpretation_status=? WHERE page_number<>1").param(status).update();
                s.jdbc().sql("UPDATE visual_assets SET interpretation_status='UNSUPPORTED' WHERE page_number=1").update();
                var source = catalog.resolveForTopic(s.scope().user().userId(), s.scope().topicId()).sources().getFirst();
                assertThat(source.visualCapability().name()).isEqualTo(status.equals("UNSUPPORTED") ? "UNAVAILABLE" : status);
                // Even when a different figure is supported, it cannot stand in for this target.
                s.mvc().perform(post(s.path(mission, check) + "/continue").with(authenticatedAs(s.scope().user())).with(csrf()))
                        .andExpect(status().isUnprocessableContent())
                        .andExpect(jsonPath("$.code").value("ACTIVITY_MATERIALIZATION_FIGURE_UNAVAILABLE"));
            }
            assertThat(s.jdbc().sql("SELECT count(*) FROM learning_activities WHERE activity_type='VISUAL'")
                    .query(Integer.class).single()).isZero();
            var alternative = s.start(material, "SOURCE_FIRST");
            var explanation = s.activity(alternative);
            assertThat(explanation.path("type").stringValue()).isEqualTo("EXPLANATION");
            assertThat(explanation.at("/content/limitations").toString()).contains("A reliable figure");
            for (int i = 0; i < 2; i++) {
                s.mvc().perform(post(s.path(alternative, explanation) + "/continue")
                        .with(authenticatedAs(s.scope().user())).with(csrf()))
                        .andExpect(status().isUnprocessableContent())
                        .andExpect(jsonPath("$.code").value("ACTIVITY_MATERIALIZATION_FIGURE_UNAVAILABLE"));
                assertThat(s.activity(alternative).path("id")).isEqualTo(explanation.path("id"));
            }
            assertThat(s.jdbc().sql("SELECT count(*) FROM learning_activities WHERE study_mission_id=?")
                    .param(alternative).query(Integer.class).single()).isOne();
            assertThat(s.jdbc().sql("SELECT count(*) FROM evidence_events WHERE event_type='VISUAL_IDENTIFICATION'")
                    .query(Integer.class).single()).isZero();
        }
    }

    @Test
    void distinctTargetsInOneTopicBindDifferentFiguresAnswersAndEvidence() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true")) {
            var s = Phase9Scenario.create(context);
            var material = s.existingAtlas();
            for (var target : List.of("Tricuspid valve", "Mitral valve")) {
                boolean mitral = target.equals("Mitral valve");
                var mission = s.start(material, "STRICT_SOURCE", target);
                var visual = s.reachFigure(mission);
                assertThat(visual.at("/sources/0/pageNumber").intValue()).isEqualTo(mitral ? 2 : 1);
                assertThat(visual.at(mitral ? "/content/options/1/text" : "/content/options/0/text").stringValue())
                        .isEqualTo(target);
                s.answer(mission, visual, mitral ? "B" : "A", "CORRECT");
            }
            for (String table : List.of("evidence_events", "learning_evidence")) {
                String dimension = table.equals("evidence_events") ? "event_type" : "evidence_dimension";
                assertThat(s.jdbc().sql("SELECT concept_key FROM " + table + " WHERE topic_id=? AND " + dimension
                        + "='VISUAL_IDENTIFICATION'").param(s.scope().topicId()).query(String.class).list())
                        .containsExactlyInAnyOrder("visual:tricuspid valve", "visual:mitral valve");
            }
        }
    }

    @Test
    void revokedFigureLeavesOwnedMissionReadableAndLifecycleAvailable() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true")) {
            var s = Phase9Scenario.create(context);
            var material = s.existingAtlas();
            var mission = s.start(material);
            var visual = s.reachFigure(mission);
            var path = "/api/study-missions/" + mission;
            var activity = s.path(mission, visual);
            s.jdbc().sql("UPDATE materials SET status='DELETED' WHERE id=?").param(material).update();
            for (int i = 0; i < 2; i++) {
                var reloaded = s.activity(mission);
                assertThat(reloaded.path("id")).isEqualTo(visual.path("id"));
                assertThat(reloaded.at("/content/limitation").stringValue()).contains("figure is unavailable");
                assertThat(reloaded.path("sources").isEmpty()).isTrue();
                assertThat(reloaded.toString()).doesNotContain("sourceReferenceId", "question", "options", "caption");
            }
            s.mvc().perform(get(path).with(authenticatedAs(s.other()))).andExpect(status().isNotFound());
            s.mvc().perform(get(activity + "/figures/" + visual.at("/content/sourceReferenceId").stringValue())
                    .with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
            s.mvc().perform(post(activity + "/responses").with(authenticatedAs(s.scope().user())).with(csrf())
                    .contentType("application/json").content("{\"selectedOption\":\"A\"}"))
                    .andExpect(status().isUnprocessableContent());
            for (String transition : List.of("pause", "resume", "stop")) {
                s.mvc().perform(post(path + "/" + transition).with(authenticatedAs(s.scope().user())).with(csrf()))
                        .andExpect(status().isOk());
                assertThat(s.activity(mission).at("/content/limitation").stringValue()).contains("unavailable");
            }
            assertThat(s.jdbc().sql("SELECT count(*) FROM student_attempts WHERE learning_activity_id=?")
                    .param(UUID.fromString(visual.path("id").stringValue())).query(Integer.class).single()).isZero();
        }
    }

    @Test
    void missingExactQualificationPreventsAVisualActivityOrAttempt() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--phase9.qualified=false", "--hippocampus.learning.deterministic-pilot=true")) {
            var s = Phase9Scenario.create(context);
            var mission = s.start(s.existingAtlas());
            s.advance(mission,s.activity(mission));
            var check = s.activity(mission);
            s.answer(mission,check,"A","CORRECT");
            s.mvc().perform(post(s.path(mission,check) + "/continue").with(authenticatedAs(s.scope().user())).with(csrf()))
                    .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("ACTIVITY_MATERIALIZATION_FIGURE_UNAVAILABLE"));
            assertThat(s.jdbc().sql("SELECT count(*) FROM learning_activities WHERE activity_type='VISUAL'").query(Integer.class).single()).isZero();
        }
    }
}
