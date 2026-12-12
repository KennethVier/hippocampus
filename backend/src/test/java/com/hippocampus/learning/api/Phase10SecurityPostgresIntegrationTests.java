package com.hippocampus.learning.api;

import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.testing.PostgresIntegrationTestSupport;

class Phase10SecurityPostgresIntegrationTests extends PostgresIntegrationTestSupport {
    @TempDir Path storage;

    @Test
    void currentCitationRequiresLiveScopeAndApprovedAnsweredFigure() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--phase10.observe-store=true", "--hippocampus.learning.deterministic-pilot=true")) {
            var s = Phase9Scenario.create(context);
            var db = s.jdbc();
            var owner = s.scope().user();
            var material = s.existingAtlas();
            var version = db.sql("SELECT active_version_id FROM materials WHERE id=?").param(material).query(UUID.class).single();
            var key = new BinaryObjectKey(version + "/viewer-marker.pdf");
            var bytes = Files.readAllBytes(Path.of("src/test/resources/phase10/viewer-marker.pdf"));
            var store = context.getBean(BinaryObjectStore.class);
            store.put(key, new ByteArrayInputStream(bytes), bytes.length);
            db.sql("UPDATE materials SET mime_type='application/pdf' WHERE id=?").param(material).update();
            db.sql("UPDATE material_versions SET storage_key=? WHERE id=?").params(key.value(), version).update();
            var mission = s.start(material);
            var visual = s.reachFigure(mission);
            String base = s.path(mission, visual);
            String prefix = base + "/citations/";
            String citation = prefix + visual.at("/content/sourceReferenceId").stringValue();
            String read = "/api/study-missions/" + mission;
            clearInvocations(store);
            assertHidden(s, mission);
            deny(s, citation);
            s.mvc().perform(post(base + "/responses").with(authenticatedAs(owner)).with(csrf())
                    .contentType("application/json").content("{\"selectedOption\":\"Z\"}")).andExpect(status().is4xxClientError());
            assertHidden(s, mission);
            deny(s, citation);
            verify(store, never()).get(eq(key), any());

            s.answer(mission, visual, "B", "INCORRECT");
            assertRecorded(s, mission, "B", "INCORRECT");
            for (String url : new String[]{citation, "/api/materials/" + material + "/versions/" + version + "/original"}) {
                s.mvc().perform(get(url).with(authenticatedAs(owner))).andExpect(status().isOk())
                        .andExpect(header().string("Cache-Control", "private, no-store"))
                        .andExpect(header().string("Content-Disposition", "inline"))
                        .andExpect(header().string("Content-Security-Policy", "sandbox"))
                        .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                        .andExpect(content().contentTypeCompatibleWith("application/pdf")).andExpect(content().bytes(bytes));
            }
            verify(store, times(2)).get(eq(key), any());
            clearInvocations(store);
            s.mvc().perform(get(citation)).andExpect(status().isUnauthorized());
            for (String url : new String[]{read, citation}) {
                var denied = s.mvc().perform(get(url).with(authenticatedAs(s.other()))).andExpect(status().isNotFound())
                        .andReturn().getResponse();
                assertThat(denied.getContentAsString()).doesNotContain("recordedAnswer", "Tricuspid", key.value());
            }
            var foreign = ReviewQueuePostgresIntegrationTests.topic(db, s.other(), "Other");
            deny(s, prefix + ReviewQueuePostgresIntegrationTests.source(db, s.other(), foreign.topicId()));
            var second = s.start(material);
            deny(s, citation.replace(visual.path("id").stringValue(), s.activity(second).path("id").stringValue()));
            var node = UUID.randomUUID();
            db.sql("INSERT INTO document_nodes(id,material_version_id,node_type,detection_origin,created_at) VALUES (?,?,'SECTION','NATIVE',now())")
                    .params(node,version).update();
            db.sql("UPDATE mission_materials SET document_node_id=? WHERE study_mission_id=?").params(node,mission).update();
            deny(s, citation);
            db.sql("UPDATE mission_materials SET document_node_id=NULL WHERE study_mission_id=?").param(mission).update();
            var topic = s.scope().topicId();
            db.sql("UPDATE topics SET status='ARCHIVED' WHERE id=?").param(topic).update();
            deny(s, citation);
            db.sql("UPDATE topics SET status='ACTIVE' WHERE id=?").param(topic).update();
            db.sql("UPDATE subjects SET status='ARCHIVED' WHERE id=(SELECT subject_id FROM topics WHERE id=?)").param(topic).update();
            deny(s, citation);
            db.sql("UPDATE subjects SET status='ACTIVE' WHERE id=(SELECT subject_id FROM topics WHERE id=?)").param(topic).update();
            db.sql("UPDATE materials SET status='DELETED' WHERE id=?").param(material).update();
            deny(s, citation);
            UUID replacement = UUID.randomUUID();
            db.sql("INSERT INTO material_versions(id,material_id,version_number,processing_status,created_at) VALUES (?,?,2,'READY',now())")
                    .params(replacement, material).update();
            db.sql("UPDATE materials SET status='READY',active_version_id=? WHERE id=?").params(replacement,material).update();
            deny(s, citation);
            db.sql("UPDATE materials SET active_version_id=? WHERE id=?").params(version,material).update();
            verify(store, never()).get(eq(key), any());

            store.delete(key);
            var failure = s.mvc().perform(get(citation).with(authenticatedAs(owner))).andExpect(status().isInternalServerError())
                    .andExpect(jsonPath("$.code").value("INTERNAL_ERROR")).andReturn().getResponse();
            assertThat(failure.getContentAsString()).doesNotContain(key.value(), storage.toString(), "BinaryObject", "Exception");
            store.put(key, new ByteArrayInputStream(bytes), bytes.length);
            clearInvocations(store);
            var approval = db.sql("SELECT id FROM current_figure_approvals WHERE material_id=? AND target=?")
                    .params(material, Phase9FixtureConfiguration.TARGET).query(UUID.class).single();
            s.operator().revoke(owner.userId(), approval);
            deny(s, citation);
            assertHidden(s, mission);
            verify(store, never()).get(eq(key), any());
        }
    }

    @Test
    void readOnlyProjectionRequiresValidatedDeterministicSelection() throws Exception {
        resetPostgresSchema();
        try (var context = startApplicationWithFlywayAndArguments(new Class<?>[]{Phase9FixtureConfiguration.class},
                "--phase9.storage=" + storage, "--hippocampus.learning.deterministic-pilot=true")) {
            var s = Phase9Scenario.create(context);
            var mission = s.start(s.existingAtlas());
            s.advance(mission, s.activity(mission));
            var check = s.activity(mission);
            var id = UUID.fromString(check.path("id").stringValue());
            assertHidden(s, mission);
            s.answer(mission, check, "A", "CORRECT");
            assertRecorded(s, mission, "A", "CORRECT");
            var db = s.jdbc();
            db.sql("UPDATE student_attempts SET response_text='Z' WHERE learning_activity_id=?").param(id).update();
            assertHidden(s, mission);
            db.sql("UPDATE student_attempts SET response_text='Historical private prose', deterministic_result=NULL WHERE learning_activity_id=?")
                    .param(id).update();
            assertHidden(s, mission);
            assertThat(s.activity(mission).toString()).doesNotContain("Historical private prose");
            db.sql("UPDATE student_attempts SET response_text='A', deterministic_result='CORRECT' WHERE learning_activity_id=?")
                    .param(id).update();
            db.sql("""
                    UPDATE generated_artifacts SET content_payload='{}'::jsonb
                    WHERE id=(SELECT generated_artifact_id FROM learning_activities WHERE id=?)
                    """).param(id).update();
            deny(s, "/api/study-missions/" + mission);
        }
    }

    private static void deny(Phase9Scenario s, String path) throws Exception {
        s.mvc().perform(get(path).with(authenticatedAs(s.scope().user()))).andExpect(status().isNotFound());
    }

    private static void assertHidden(Phase9Scenario s, UUID mission) throws Exception {
        assertThat(s.activity(mission).toString()).doesNotContain("recordedAnswer", "expectedAnswer", "correctOption",
                "correctConcepts", "missingConcepts", "feedback", "explanation");
    }

    private static void assertRecorded(Phase9Scenario s, UUID mission, String option, String result) throws Exception {
        String counts = "SELECT (SELECT count(*) FROM student_attempts) AS attempts, (SELECT count(*) FROM evidence_events) AS events, "
                + "(SELECT count(*) FROM generated_artifacts) AS artifacts";
        var before = s.jdbc().sql(counts).query().singleRow();
        var calls = s.context().getBean(Phase9FixtureConfiguration.FixtureProvider.class).executions;
        int beforeCalls = calls.get();
        for (int i = 0; i < 2; i++) {
            var recorded = s.activity(mission).path("recordedAnswer");
            assertThat(recorded.path("optionId").stringValue()).isEqualTo(option);
            assertThat(recorded.path("outcome").stringValue()).isEqualTo(result);
            assertThat(recorded.path("feedback").stringValue()).isNotBlank();
        }
        assertThat(s.jdbc().sql(counts).query().singleRow()).isEqualTo(before);
        assertThat(calls.get()).isEqualTo(beforeCalls);
    }
}
