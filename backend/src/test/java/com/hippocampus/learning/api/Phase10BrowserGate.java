package com.hippocampus.learning.api;

import static com.hippocampus.testing.security.OwnershipAssertions.notFoundWithoutForeignData;
import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class Phase10BrowserGate {
    @Test
    void desktopJourney() throws Exception {
        Phase8AdaptiveMvpBrowserGate.runBrowser(1366);
    }

    @Test
    void mobileJourney() throws Exception {
        Phase8AdaptiveMvpBrowserGate.runBrowser(320);
    }

    record Section(UUID topic, UUID material, UUID version, UUID node, UUID reference) {}

    static Section prepare(Phase8AdaptiveMvpScenario scenario) throws Exception {
        var jdbc = scenario.jdbc();
        var mvc = scenario.mvc();
        var owner = scenario.scope().user();
        var other = scenario.other();
        var topic = scenario.scope().topicId();
        var material = scenario.materialId();
        var version = jdbc.sql("SELECT active_version_id FROM materials WHERE id=?").param(material)
                .query(UUID.class).single();
        String path = "/api/materials/" + material + "/versions/" + version;
        mvc.perform(get("/api/study-workspace?topicId=" + topic).with(authenticatedAs(other)))
                .andExpect(notFoundWithoutForeignData(Phase8AdaptiveMvpScenario.TOPIC_NAME));
        mvc.perform(get(path).with(authenticatedAs(other))).andExpect(notFoundWithoutForeignData("Review source"));
        mvc.perform(get(path + "/original").with(authenticatedAs(other)))
                .andExpect(notFoundWithoutForeignData("Grounded source content"));
        mvc.perform(get("/api/study-missions/" + scenario.initialId() + "/summary").with(authenticatedAs(owner)))
                .andExpect(status().isNotFound());
        mvc.perform(post(path + "/topics/" + topic).with(authenticatedAs(owner))).andExpect(status().isForbidden());
        mvc.perform(post(path + "/topics/" + topic).with(authenticatedAs(other)).with(csrf()))
                .andExpect(notFoundWithoutForeignData("Review source"));
        mvc.perform(post(path + "/topics/" + topic + "?node=" + UUID.randomUUID()).with(authenticatedAs(owner)).with(csrf()))
                .andExpect(status().isNotFound());

        var ordinary = ReviewQueuePostgresIntegrationTests.topic(jdbc, owner, "Ordinary practice");
        var fresh = ReviewQueuePostgresIntegrationTests.topic(jdbc, owner, "Conflicting launch");
        mvc.perform(post(path + "/topics/" + fresh.topicId()).with(authenticatedAs(owner)).with(csrf()))
                .andExpect(status().isNoContent());
        race(scenario, fresh.topicId(), version, "Compare the observations", 200, 409);
        assertThat(jdbc.sql("SELECT count(*) FROM study_missions WHERE topic_id=?")
                .param(fresh.topicId()).query(Integer.class).single()).isOne();
        var second = ReviewQueuePostgresIntegrationTests.topic(jdbc, owner, "Section practice");
        for (int i = 0; i < 2; i++) {
            mvc.perform(post(path + "/topics/" + second.topicId()).with(authenticatedAs(owner)).with(csrf()))
                    .andExpect(status().isNoContent());
            if (i == 0) {
                mvc.perform(post("/api/topics/" + second.topicId() + "/study-mission").with(authenticatedAs(owner))
                        .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                        {"objective":"Obsolete source","minutes":30,"materialId":"%s","versionId":"%s"}
                        """.formatted(material, UUID.randomUUID()))).andExpect(status().isNotFound());
                assertThat(jdbc.sql("SELECT count(*) FROM study_missions WHERE topic_id=?").param(second.topicId())
                        .query(Integer.class).single()).isZero();
            }
            if (i == 0) {
                race(scenario, second.topicId(), version, "Trace the evidence", 200, 200);
                race(scenario, second.topicId(), version, "Another objective", 200, 409);
                assertThat(launch(scenario, second.topicId(), UUID.randomUUID(), "Trace the evidence", null)).isEqualTo(409);
                assertThat(launch(scenario, second.topicId(), version, "Trace the evidence", UUID.randomUUID())).isEqualTo(409);
            }
            mvc.perform(post("/api/topics/" + second.topicId() + "/study-mission").with(authenticatedAs(owner))
                    .with(csrf()).contentType(MediaType.APPLICATION_JSON).content("""
                    {"objective":"Trace the evidence","minutes":30,"materialId":"%s","versionId":"%s"}
                    """.formatted(material, version))).andExpect(status().isOk());
        }
        assertThat(jdbc.sql("SELECT count(*) FROM study_missions WHERE topic_id=?").param(second.topicId())
                .query(Integer.class).single()).isOne();

        jdbc.sql("""
                INSERT INTO materials (id,user_id,title,material_type,status,created_at,updated_at)
                VALUES (?,?,'Incomplete atlas','PDF','PARTIALLY_READY',now(),now())
                """).params(UUID.randomUUID(), owner.userId()).update();
        return sectionFixture(jdbc, owner.userId(), ordinary.topicId());
    }

    private static Section sectionFixture(org.springframework.jdbc.core.simple.JdbcClient jdbc, UUID owner, UUID topic) {
        UUID material = UUID.randomUUID();
        UUID version = UUID.randomUUID();
        UUID root = UUID.randomUUID();
        UUID chosen = UUID.randomUUID();
        UUID reference = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO materials (id,user_id,title,material_type,status,created_at,updated_at)
                VALUES (?,?,'Section atlas','PDF','READY',now(),now())
                """).params(material, owner).update();
        jdbc.sql("""
                INSERT INTO material_versions (id,material_id,version_number,processing_status,page_count,created_at)
                VALUES (?,?,1,'READY',2,now())
                """).params(version, material).update();
        jdbc.sql("UPDATE materials SET active_version_id=? WHERE id=?").params(version, material).update();
        jdbc.sql("""
                INSERT INTO processing_jobs (id,user_id,material_version_id,job_type,status,priority,max_attempts,
                    processing_version,created_at,completed_at,updated_at)
                VALUES (?,?,?,'STRUCTURE_DETECT','COMPLETED',1,3,'phase10',now(),now(),now())
                """).params(UUID.randomUUID(), owner, version).update();
        jdbc.sql("""
                INSERT INTO document_nodes (id,material_version_id,node_type,title,ordinal,start_page,end_page,detection_origin,created_at)
                VALUES (?,?,'DOCUMENT','Section atlas',1,1,2,'NATIVE',now())
                """).params(root, version).update();
        for (int page = 1; page <= 2; page++) {
            UUID node = page == 2 ? chosen : UUID.randomUUID();
            UUID chunk = UUID.randomUUID();
            String title = page == 2 ? "Ventricular ejection" : "Atrial filling";
            jdbc.sql("""
                    INSERT INTO document_nodes (id,material_version_id,parent_id,node_type,title,ordinal,start_page,end_page,detection_origin,created_at)
                    VALUES (?,?,?,'SECTION',?,?,?,?,'NATIVE',now())
                    """).params(node, version, root, title, page + 1, page, page).update();
            jdbc.sql("""
                    INSERT INTO chunks (id,material_version_id,document_node_id,chunk_index,content,page_start,page_end,
                        content_type,extraction_method,quality,is_active,created_at)
                    VALUES (?,?,?,?,?,?,?,'TEXT','NATIVE','STRONG',true,now())
                    """).params(chunk, version, node, page, page == 2
                            ? "Blood leaves the left ventricle through the aortic valve."
                            : "The pulmonary veins return blood to the left atrium.", page, page).update();
            jdbc.sql("""
                    INSERT INTO source_references (id,material_id,material_version_id,document_node_id,chunk_id,
                        page_number,display_label,created_at) VALUES (?,?,?,?,?,?,?,now())
                    """).params(page == 2 ? reference : UUID.randomUUID(), material, version, node, chunk, page, title).update();
        }
        return new Section(topic, material, version, chosen, reference);
    }

    private static void race(Phase8AdaptiveMvpScenario scenario, UUID topic, UUID version,
                             String otherObjective, int firstStatus, int secondStatus) throws Exception {
        var barrier = new java.util.concurrent.CyclicBarrier(2);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> {
                barrier.await(10, java.util.concurrent.TimeUnit.SECONDS);
                return launch(scenario, topic, version, "Trace the evidence", null);
            });
            var second = pool.submit(() -> {
                barrier.await(10, java.util.concurrent.TimeUnit.SECONDS);
                return launch(scenario, topic, version, otherObjective, null);
            });
            assertThat(java.util.List.of(first.get(), second.get())).containsExactlyInAnyOrder(firstStatus, secondStatus);
        }
    }

    private static int launch(Phase8AdaptiveMvpScenario scenario, UUID topic, UUID version,
                              String objective, UUID node) throws Exception {
        var result = scenario.mvc().perform(post("/api/topics/" + topic + "/study-mission")
                .with(authenticatedAs(scenario.scope().user())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"objective":"%s","minutes":30,"materialId":"%s","versionId":"%s","documentNodeId":%s}
                """.formatted(objective, scenario.materialId(), version, node == null ? "null" : "\"" + node + "\"")));
        int statusCode = result.andReturn().getResponse().getStatus();
        if (statusCode == 409) {
            result.andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                    .jsonPath("$.code").value("STUDY_MISSION_INTENT_CONFLICT"));
        }
        return statusCode;
    }

    static void assertOrdinaryEvidence(Phase8AdaptiveMvpScenario scenario, Section section) {
        var jdbc = scenario.jdbc();
        UUID owner = scenario.scope().user().userId();
        UUID mission = jdbc.sql("""
                SELECT id FROM study_missions WHERE topic_id=?
                """).param(section.topic()).query(UUID.class).single();
        assertThat(jdbc.sql("""
                SELECT o.objective_text FROM study_missions m JOIN learning_objectives o ON o.study_mission_id=m.id
                WHERE m.id=? AND m.user_id=? AND m.review_record_id IS NULL
                  AND m.status='COMPLETED' AND m.available_time_minutes=35
                """).params(mission, owner).query(String.class).list()).containsExactly("Explain the recorded observation");
        assertThat(jdbc.sql("SELECT * FROM mission_materials WHERE study_mission_id=?").param(mission)
                .query((rs, index) -> {
                    assertThat(rs.getObject("material_id", UUID.class)).isEqualTo(section.material());
                    assertThat(rs.getObject("material_version_id", UUID.class)).isEqualTo(section.version());
                    return rs.getObject("document_node_id", UUID.class);
                }).single()).isEqualTo(section.node());

        record Activity(UUID id, String action, String status) {}
        record Attempt(UUID id, UUID activity, UUID user, int number, String response, String evaluation, String result) {}
        record Event(UUID activity, UUID attempt, UUID user, UUID topic, String type, String outcome) {}

        var activities = jdbc.sql("""
                SELECT id, represented_action_type, status FROM learning_activities
                WHERE study_mission_id=? ORDER BY sequence_number
                """).param(mission).query((rs, index) -> new Activity(rs.getObject(1, UUID.class),
                        rs.getString(2), rs.getString(3))).list();
        assertThat(activities).extracting(Activity::action).containsExactly(
                "UNDERSTAND", "UNDERSTANDING_CHECK", "RETRIEVE", "CONNECT", "APPLY", "FEEDBACK", "REFLECT");
        assertThat(activities).extracting(Activity::status).containsOnly("COMPLETED");
        var ids = activities.stream().map(Activity::id).toList();
        var assessed = ids.subList(1, 5);
        var attempts = jdbc.sql("""
                SELECT id, learning_activity_id, user_id, attempt_number, response_text, evaluation_status, deterministic_result
                FROM student_attempts WHERE learning_activity_id IN (:ids)
                """).param("ids", ids).query((rs, index) -> new Attempt(rs.getObject(1, UUID.class),
                        rs.getObject(2, UUID.class), rs.getObject(3, UUID.class), rs.getInt(4), rs.getString(5),
                        rs.getString(6), rs.getString(7))).list();
        assertThat(attempts).extracting(Attempt::activity).containsExactlyInAnyOrderElementsOf(assessed);
        // Include events linked on either side so mismatched activity/attempt pairs cannot disappear.
        var events = jdbc.sql("""
                SELECT learning_activity_id, student_attempt_id, user_id, topic_id, event_type, outcome
                FROM evidence_events WHERE learning_activity_id IN (:ids) OR student_attempt_id IN (:attempts)
                """).param("ids", ids).param("attempts", attempts.stream().map(Attempt::id).toList())
                .query((rs, index) -> new Event(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                        rs.getObject(3, UUID.class), rs.getObject(4, UUID.class), rs.getString(5), rs.getString(6))).list();
        assertThat(events).extracting(Event::activity).containsExactlyInAnyOrderElementsOf(assessed);
        var types = java.util.List.of("UNDERSTANDING_ATTEMPT", "RETRIEVAL_ATTEMPT", "CONNECTION_ATTEMPT", "APPLICATION_ATTEMPT");
        for (var attempt : attempts) {
            assertThat(attempt).isEqualTo(new Attempt(attempt.id(), attempt.activity(), owner, 1, "A", "CORRECT", "CORRECT"));
            assertThat(events).contains(new Event(attempt.activity(), attempt.id(), owner, section.topic(),
                    types.get(assessed.indexOf(attempt.activity())), "CORRECT"));
        }
        for (UUID activity : ids.subList(0, 5)) {
            assertThat(jdbc.sql("SELECT source_reference_id FROM activity_source_references WHERE learning_activity_id=?")
                    .param(activity).query(UUID.class).list()).containsExactly(section.reference());
        }
    }
}
