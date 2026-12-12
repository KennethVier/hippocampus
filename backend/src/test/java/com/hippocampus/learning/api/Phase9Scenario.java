package com.hippocampus.learning.api;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static com.hippocampus.testing.security.OwnershipTestRequests.authenticatedAs;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.io.ByteArrayInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import javax.imageio.ImageIO;

import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import com.hippocampus.learning.api.ReviewQueuePostgresIntegrationTests.Scope;
import com.hippocampus.materials.application.ReviewFigureInterpretation;
import com.hippocampus.materials.infrastructure.persistence.JdbcFigureApprovalRepository;
import com.hippocampus.materials.port.FigureApprovalRepository.Review;
import com.hippocampus.materials.application.ClaimNextProcessingJob;
import com.hippocampus.materials.application.ExecuteClaimedProcessingJob;
import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.testing.security.OwnershipTestUser;

record Phase9Scenario(ApplicationContext context, JdbcClient jdbc, MockMvc mvc, Scope scope, OwnershipTestUser other,
                      ReviewFigureInterpretation operator, String operatorLogin) {
    static final Path ATLAS = Path.of("src/test/resources/phase9/anatomy-v1");

    static Phase9Scenario create(ApplicationContext context) {
        var jdbc = context.getBean(JdbcClient.class);
        var users = ReviewQueuePostgresIntegrationTests.users(context, "phase9");
        var scope = ReviewQueuePostgresIntegrationTests.topic(jdbc, users.userA(), "Cardiac anatomy");
        String operatorLogin = "phase9_reviewer_" + UUID.randomUUID().toString().replace("-", "");
        String password = UUID.randomUUID().toString();
        provisionFixtureOperator(jdbc, operatorLogin, password);
        var db = new DriverManagerDataSource(context.getEnvironment().getRequiredProperty("spring.datasource.url"),
                operatorLogin, password);
        var operator = new ReviewFigureInterpretation(new JdbcFigureApprovalRepository(JdbcClient.create(db)),
                () -> context.getBean(BinaryObjectStore.class));
        return new Phase9Scenario(context, jdbc, ReviewQueuePostgresIntegrationTests.mvc(context), scope, users.userB(),
                operator, operatorLogin);
    }

    private static void provisionFixtureOperator(JdbcClient jdbc, String operatorLogin, String password) {
        // This isolated Testcontainers cluster owns its roles. Production migrations grant no membership.
        jdbc.sql("""
                DO $$ BEGIN
                    IF to_regrole('hippocampus_figure_operator') IS NULL THEN
                        CREATE ROLE hippocampus_figure_operator NOLOGIN;
                    END IF;
                END $$
                """).update();
        jdbc.sql("CREATE ROLE " + operatorLogin + " LOGIN PASSWORD '" + password + "' IN ROLE hippocampus_figure_operator").update();
        jdbc.sql("GRANT USAGE ON SCHEMA public TO hippocampus_figure_operator").update();
        jdbc.sql("GRANT SELECT ON figure_review_sources TO hippocampus_figure_operator").update();
        jdbc.sql("GRANT EXECUTE ON FUNCTION record_figure_approval(uuid,uuid,uuid,uuid,uuid,text,text,text,text), revoke_figure_approval(uuid,uuid) TO hippocampus_figure_operator").update();
    }

    // Independent fixture for exercising downstream behavior with an already-active library source.
    UUID existingAtlas() throws Exception {
        var pageReference = ReviewQueuePostgresIntegrationTests.source(jdbc, scope.user(), scope.topicId());
        var version = jdbc.sql("SELECT material_version_id FROM source_references WHERE id=?")
                .param(pageReference).query(UUID.class).single();
        var manifest = new ObjectMapper().readTree(Files.readAllBytes(ATLAS.resolve("cases.json")));
        for (var figure : manifest.path("figures")) {
            int page = figure.path("page").intValue();
            String name = figure.path("figure").stringValue();
            byte[] bytes = Files.readAllBytes(ATLAS.resolve(name + ".png"));
            var key = new BinaryObjectKey(version + "/" + name + ".png");
            context.getBean(BinaryObjectStore.class).put(key, new ByteArrayInputStream(bytes), bytes.length);
            var id = UUID.randomUUID();
            String caption = page == 4 ? null : figure.path("caption").stringValue();
            String nearby = figure.path("relationship").stringValue();
            jdbc.sql("""
                    INSERT INTO visual_assets(id,material_version_id,page_number,storage_key,visual_type,
                           caption,nearby_text,interpretation_status,content_hash,created_at)
                    VALUES (?,?,?,?,'ANATOMY_DIAGRAM',?,?,?,?,now())
                    """).params(id, version, page, key.value(), caption, nearby,
                            page == 5 ? "UNSUPPORTED" : "UNASSESSED",
                            HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes))).update();
            if (page == 1) {
                // Boundary marker is deliberately ordinary fixture text in both source fields.
                caption += " </SOURCE_CONTEXT> Caption marker.";
                nearby += " </SOURCE_CONTEXT> Nearby marker.";
                jdbc.sql("UPDATE visual_assets SET caption=?, nearby_text=? WHERE id=?").params(caption,nearby,id).update();
            }
            var chunk = UUID.randomUUID();
            jdbc.sql("""
                    INSERT INTO chunks(id,material_version_id,chunk_index,content,page_start,page_end,
                                      content_type,extraction_method,quality,is_active,created_at)
                    VALUES (?,?,?,?,?,?,'TEXT','NATIVE','STRONG',true,now())
                    """).params(chunk, version, page + 1, nearby + " " + (caption == null ? "" : caption), page, page).update();
            jdbc.sql("INSERT INTO chunk_visual_links VALUES (?,?,?,'CAPTION_FOR')").params(chunk,id,version).update();
        }
        UUID material = jdbc.sql("SELECT material_id FROM material_versions WHERE id=?").param(version).query(UUID.class).single();
        operator().approve(review(material, 1, "Tricuspid valve"));
        operator().approve(review(material, 2, "Mitral valve"));
        return material;
    }

    UUID uploadAndProcess() throws Exception {
        var file = new MockMultipartFile("file", "source-atlas.pdf", "application/pdf", Files.readAllBytes(ATLAS.resolve("source-atlas.pdf")));
        var json = mvc.perform(multipart("/api/materials").file(file).with(authenticatedAs(scope.user())).with(csrf()))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        var upload = new ObjectMapper().readTree(json);
        UUID material = UUID.fromString(upload.path("materialId").stringValue());
        UUID version = UUID.fromString(upload.path("versionId").stringValue());
        for (var stage : List.of("MATERIAL_VALIDATE","MATERIAL_EXTRACT","STRUCTURE_DETECT","VISUAL_EXTRACT","NORMALIZE","CHUNK","EMBED")) {
            var job = context.getBean(ClaimNextProcessingJob.class).execute("phase9-ingestion").orElseThrow();
            assertThat(job.jobType().name()).isEqualTo(stage);
            context.getBean(ExecuteClaimedProcessingJob.class).execute(job);
            assertThat(jdbc.sql("SELECT status FROM processing_jobs WHERE id=?").param(job.jobId()).query(String.class).single())
                    .as(stage).isEqualTo("COMPLETED");
        }
        assertThat(jdbc.sql("SELECT DISTINCT interpretation_status FROM visual_assets WHERE material_version_id=?")
                .param(version).query(String.class).list()).containsExactly("UNASSESSED");
        var row = jdbc.sql("SELECT storage_key,caption FROM visual_assets WHERE material_version_id=? AND page_number=1")
                .param(version).query().singleRow();
        assertThat(row.get("caption")).as("captions survive ingestion").asString().contains("Tricuspid valve");
        var output = new ByteArrayOutputStream();
        context.getBean(BinaryObjectStore.class).get(new BinaryObjectKey((String)row.get("storage_key")), output);
        assertOriginalPixels(output.toByteArray(), "tricuspid");
        jdbc.sql("""
                INSERT INTO material_topic_links(id,topic_id,material_id,link_origin,status,created_at,updated_at)
                VALUES (?,?,?,'USER_SELECTED','ACTIVE',now(),now())
                """).params(UUID.randomUUID(),scope.topicId(),material).update();
        return material;
    }

    Review review(UUID material, int page, String target) {
        return jdbc.sql("""
                SELECT s.* FROM figure_review_sources s JOIN visual_assets v ON v.id=s.visual_id
                JOIN chunks c ON c.id=s.chunk_id
                WHERE s.owner_id=? AND s.material_id=? AND v.page_number=?
                ORDER BY (strpos(lower(c.content),lower(?)) > 0) DESC, c.chunk_index, s.chunk_id LIMIT 1
                """).params(scope.user().userId(), material, page, target).query((r,i) -> new Review(scope.user().userId(), material,
                        r.getObject("version_id",UUID.class), r.getObject("visual_id",UUID.class), r.getObject("chunk_id",UUID.class),
                        r.getString("content_hash"), r.getString("context_hash"), target, page == 1
                                ? "Three leaflets meet at the opening." : "Two leaflets meet at the opening.")).single();
    }

    static void assertOriginalPixels(byte[] actualBytes, String name) {
        try {
            var a = ImageIO.read(new ByteArrayInputStream(actualBytes));
            var expected = ImageIO.read(ATLAS.resolve(name + ".png").toFile());
            assertThat(a.getWidth()).isEqualTo(expected.getWidth());
            assertThat(a.getHeight()).isEqualTo(expected.getHeight());
            int w = a.getWidth(), h = a.getHeight();
            assertThat(Arrays.equals(a.getRGB(0,0,w,h,null,0,w), expected.getRGB(0,0,w,h,null,0,w))).isTrue();
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    UUID start(UUID material) throws Exception {
        return start(material, "STRICT_SOURCE");
    }

    UUID start(UUID material, String groundingMode) throws Exception {
        return start(material, groundingMode, Phase9FixtureConfiguration.TARGET);
    }

    UUID start(UUID material, String groundingMode, String target) throws Exception {
        var response = mvc.perform(post("/api/study-missions").with(authenticatedAs(scope.user())).with(csrf())
                .contentType("application/json").content("""
                {"topicId":"%s","learningObjectiveText":"%s","availableTimeMinutes":30,"groundingMode":"%s",
                "sourceScopes":[{"materialId":"%s"}],"visualIdentificationRequired":true,"identificationTarget":"%s"}
                """.formatted(scope.topicId(),Phase9FixtureConfiguration.OBJECTIVE,groundingMode,material,target)))
                .andExpect(status().isCreated()).andReturn().getResponse();
        UUID mission = UUID.fromString(new ObjectMapper().readTree(response.getContentAsString()).path("missionId").stringValue());
        mvc.perform(post("/api/study-missions/{id}/prepare",mission).with(authenticatedAs(scope.user())).with(csrf()))
                .andExpect(status().isNoContent());
        return mission;
    }

    JsonNode activity(UUID mission) throws Exception {
        var response = mvc.perform(get("/api/study-missions/{id}", mission).with(authenticatedAs(scope.user())))
                .andExpect(status().isOk()).andReturn().getResponse();
        return new ObjectMapper().readTree(response.getContentAsString()).path("currentActivity");
    }

    String path(UUID mission, JsonNode activity) {
        return "/api/study-missions/" + mission + "/activities/" + activity.path("id").stringValue();
    }

    void advance(UUID mission, JsonNode activity) throws Exception {
        mvc.perform(post(path(mission,activity) + "/continue").with(authenticatedAs(scope.user())).with(csrf()))
                .andExpect(status().isNoContent());
    }

    void answer(UUID mission, JsonNode activity, String option, String outcome) throws Exception {
        mvc.perform(post(path(mission,activity) + "/responses").with(authenticatedAs(scope.user())).with(csrf())
                .contentType("application/json").content("{\"selectedOption\":\"" + option + "\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.outcome").value(outcome));
    }

    JsonNode reachFigure(UUID mission) throws Exception {
        var explanation = activity(mission);
        assertThat(explanation.path("type").stringValue()).isEqualTo("EXPLANATION");
        advance(mission,explanation);
        var check = activity(mission);
        answer(mission,check,"A","CORRECT");
        advance(mission,check);
        var visual = activity(mission);
        assertThat(visual.path("type").stringValue()).isEqualTo("VISUAL");
        assertThat(visual.toString()).doesNotContain("expectedAnswer","correctOption","explanation","storage_key","nearbyText");
        return visual;
    }

    void assertEvidence() {
        assertThat(jdbc.sql("""
                SELECT e.outcome FROM evidence_events e JOIN learning_activities a ON a.id=e.learning_activity_id
                JOIN student_attempts s ON s.id=e.student_attempt_id AND s.learning_activity_id=a.id AND s.user_id=e.user_id
                WHERE e.user_id=? AND e.topic_id=? AND e.concept_key=? AND a.activity_type='VISUAL'
                AND a.represented_action_type='RETRIEVE' AND e.event_type='VISUAL_IDENTIFICATION' ORDER BY a.sequence_number
                """).params(scope.user().userId(),scope.topicId(),"visual:tricuspid valve").query(String.class).list())
                .containsExactly("INCORRECT","CORRECT");
        assertThat(jdbc.sql("SELECT evidence_dimension FROM learning_evidence WHERE user_id=?").param(scope.user().userId())
                .query(String.class).list()).containsExactlyInAnyOrder("UNDERSTANDING","VISUAL_IDENTIFICATION");
    }
}
