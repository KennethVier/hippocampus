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

    static void prepare(Phase8AdaptiveMvpScenario scenario) throws Exception {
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

        ReviewQueuePostgresIntegrationTests.topic(jdbc, owner, "Ordinary practice");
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
        return scenario.mvc().perform(post("/api/topics/" + topic + "/study-mission")
                .with(authenticatedAs(scenario.scope().user())).with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content("""
                {"objective":"%s","minutes":30,"materialId":"%s","versionId":"%s","documentNodeId":%s}
                """.formatted(objective, scenario.materialId(), version, node == null ? "null" : "\"" + node + "\"")))
                .andReturn().getResponse().getStatus();
    }

    static void assertOrdinaryEvidence(Phase8AdaptiveMvpScenario scenario) {
        var jdbc = scenario.jdbc();
        UUID mission = jdbc.sql("""
                SELECT m.id FROM study_missions m JOIN topics t ON m.topic_id=t.id
                JOIN learning_objectives o ON o.study_mission_id=m.id
                WHERE m.user_id=? AND t.name='Ordinary practice' AND m.review_record_id IS NULL
                  AND m.status='COMPLETED' AND m.available_time_minutes=35
                  AND o.objective_text='Explain the recorded observation'
                """).param(scenario.scope().user().userId()).query(UUID.class).single();
        assertThat(jdbc.sql("""
                SELECT count(*) FROM learning_activities a JOIN student_attempts s ON s.learning_activity_id=a.id
                LEFT JOIN evidence_events e ON e.student_attempt_id=s.id AND e.learning_activity_id=a.id
                    AND e.user_id=s.user_id AND e.outcome='CORRECT'
                WHERE a.study_mission_id=? GROUP BY a.id HAVING count(e.id)=1 AND count(s.id)=1
                """).param(mission).query(Integer.class).list()).containsExactly(1, 1, 1, 1);
    }
}
