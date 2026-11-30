package com.hippocampus.ai.evaluation;

import static com.hippocampus.ai.evaluation.GoldenAiQualification.Status.*;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.routing.ProviderId;
import com.hippocampus.ai.domain.AiOutputContract;
import com.hippocampus.ai.domain.AiTaskType;
import com.hippocampus.ai.domain.ResponseEvaluationInput;
import com.hippocampus.ai.infrastructure.provider.gemini.GeminiProviderAdapter;
import com.hippocampus.rag.domain.GroundingMode;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;
import org.springframework.ai.google.genai.GoogleGenAiRequestTestSupport;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;

class GoldenAiGenerationSettingsTests {
    private static final String SCHEMA = """
            {"type":"object","properties":{"flag":{"type":"boolean","default":null},
             "list":{"type":"array","items":{"type":"string","enum":["a","b"]}}},
             "required":["flag","list"],"additionalProperties":false,"maxProperties":2,
             "examples":[{"flag":true,"list":["a"]}]}
            """;

    @Test
    void equivalentReorderedSchemasHaveIdenticalV7IdentitiesWithoutChangingRequestOptions() throws Exception {
        String reordered = """
                {"examples":[{"list":["a"],"flag":true}],"maxProperties":2,"additionalProperties":false,
                 "required":["flag","list"],"properties":{
                   "list":{"items":{"enum":["a","b"],"type":"string"},"type":"array"},
                   "flag":{"default":null,"type":"boolean"}},"type":"object"}
                """;
        assertThat(new tools.jackson.databind.ObjectMapper().readTree(reordered))
                .isEqualTo(new tools.jackson.databind.ObjectMapper().readTree(SCHEMA));
        var inputs = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model").inputs();
        for (boolean repair : List.of(false, true)) {
            assertThat(schemaIdentity(inputs, SCHEMA, repair)).isEqualTo(schemaIdentity(inputs, reordered, repair));
        }
    }

    @Test
    void materialSchemaValuesAndArrayOrderInvalidateV7ReviewsAndOverallQualification() throws Exception {
        var inputs = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model").inputs();
        Set<String> required = new GoldenAiDatasetLoader().loadAll("v7").responseEvaluations().stream()
                .map(GoldenAiDataset.ResponseEvaluationCase::caseId).collect(java.util.stream.Collectors.toSet());
        Object output = Map.of("evaluation", "INCORRECT", "feedback", "Synthetic schema regression");
        for (boolean repair : List.of(false, true)) {
            var before = schemaIdentity(inputs, SCHEMA, repair);
            var reviews = required.stream().map(id -> new GoldenAiQualification.Review(id, before,
                    GoldenAiQualification.outputIdentity(output), PASS, PASS, "fixture-reviewer", "2026-11-04",
                    "Synthetic approval", "fixture/run.json", List.<String>of(), null)).toList();
            var acceptance = new GoldenAiQualification.Acceptance(before, PASS, "fixture/curated.txt", PASS,
                    "fixture-release-owner", "2026-11-04", "Synthetic acceptance", "fixture/acceptance.json");
            var file = new GoldenAiQualification.ReviewFile(reviews, acceptance);
            GoldenAiQualification.validate(file, required);
            var entries = required.stream().map(id -> new GoldenAiLiveEvaluationRunner.ReportEntry(
                    "RESPONSE_EVALUATION", id, "qualification-model", true, List.of(), output, "Synthetic fixture",
                    Map.<String, String>of(), "GEMINI", PASS, PASS, PASS, PENDING, "Pending", null, null, null, PENDING))
                    .toList();
            var approved = entries.stream().map(e -> GoldenAiLiveEvaluationRunner.withReview(e, before, file)).toList();
            assertThat(GoldenAiQualification.overall(approved, required, before, file)).isEqualTo(PASS);
            for (String changed : List.of(
                    SCHEMA.replace("\"boolean\"", "\"string\""),
                    SCHEMA.replace(",\"default\":null", ""),
                    SCHEMA.replace("\"default\":null", "\"default\":false"),
                    SCHEMA.replace("\"additionalProperties\":false", "\"additionalProperties\":true"),
                    SCHEMA.replace("\"maxProperties\":2", "\"maxProperties\":3"),
                    SCHEMA.replace("[\"a\",\"b\"]", "[\"a\",\"c\"]"),
                    SCHEMA.replace("[\"flag\",\"list\"]", "[\"list\",\"flag\"]"))) {
                assertThat(changed).isNotEqualTo(SCHEMA);
                var after = schemaIdentity(inputs, changed, repair);
                assertThat(after.fingerprint()).isNotEqualTo(before.fingerprint());
                var stale = entries.stream().map(e -> GoldenAiLiveEvaluationRunner.withReview(e, after, file)).toList();
                assertThat(stale).allSatisfy(e -> {
                    assertThat(e.semanticReviewStatus()).isEqualTo(PENDING);
                    assertThat(e.qualificationStatus()).isEqualTo(PENDING);
                    assertThat(e.semanticReviewRationale()).startsWith("Stale review:");
                });
                assertThat(GoldenAiQualification.overall(stale, required, after, file)).isEqualTo(PENDING);
            }
        }
    }

    private static GoldenAiQualification.Identity schemaIdentity(Map<String, String> inputs, String schema, boolean repair) {
        var initial = GoogleGenAiChatOptions.builder().model("qualification-model").maxOutputTokens(4096)
                .responseMimeType("application/json").responseSchema(repair ? null : schema).build();
        var repairOptions = GoogleGenAiChatOptions.builder().model("qualification-model").maxOutputTokens(4096)
                .responseMimeType("application/json").thinkingLevel(GoogleGenAiThinkingLevel.LOW)
                .responseSchema(repair ? schema : null).build();
        var changedInputs = new TreeMap<>(inputs);
        changedInputs.putAll(GoldenAiQualification.geminiGenerationInputs(initial, repairOptions));
        // Hashing must leave the exact outgoing JSON string untouched.
        assertThat(repair ? repairOptions.getResponseSchema() : initial.getResponseSchema()).isEqualTo(schema);
        return GoldenAiQualification.identity(changedInputs);
    }

    @Test
    void v7MetadataMatchesCapturedV9InitialAndActualBoundedRepairOptionsAndInvalidatesChangedConfiguration() throws Exception {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(response("{broken"), response("""
                {"judgments":[{"expectedConceptIndex":0,"expectedConcept":"Allows ventricular filling",
                  "studentClaims":["The delay allows ventricular filling"],"fullySupported":true,
                  "supportedComponents":["Allows ventricular filling"],"missingComponents":[],
                  "demonstratedMisconceptions":[]}],"assessability":"EVALUABLE",
                 "feedback":"The delay allows filling before contraction.","recommendedAction":"CONTINUE",
                 "sourceReferences":[],"limitations":[]}
                """));
        var request = GoldenAiLiveEvaluationRunner.request(AiTaskType.RESPONSE_EVALUATION,
                new ResponseEvaluationInput("Why AV delay?", List.of("Allows ventricular filling"),
                        "It allows ventricular filling", "The delay allows ventricular filling"),
                new GoldenAiDataset.Learner("RETRIEVE", "CURRENT_ACTIVITY", "MAINTAIN", Map.of(), List.of()),
                List.of(), GroundingMode.GENERAL_KNOWLEDGE, AiOutputContract.RESPONSE_EVALUATION,
                PromptId.RESPONSE_EVALUATION_V9);
        var entry = new GoldenAiLiveEvaluationRunner().execute(
                new GoldenAiLiveEvaluationRunner.LiveProvider(ProviderId.GEMINI, "qualification-model",
                        new GeminiProviderAdapter(model), "fixture"),
                "SEC-002", "Synthetic settings regression", request,
                new GoldenAiLiveEvaluationRunner.RequestPacer(0, ignored -> {}),
                ignored -> new GoldenAiSemanticEvaluator.Result(true, List.of()));
        assertThat(entry.contractStatus()).isEqualTo(PASS);
        ArgumentCaptor<Prompt> captured = ArgumentCaptor.forClass(Prompt.class);
        verify(model, times(2)).call(captured.capture());
        var initial = (GoogleGenAiChatOptions) captured.getAllValues().get(0).getOptions();
        var repair = (GoogleGenAiChatOptions) captured.getAllValues().get(1).getOptions();
        assertThat(initial.getThinkingLevel()).isEqualTo(GoogleGenAiThinkingLevel.LOW);
        assertThat(repair.getThinkingLevel()).isEqualTo(GoogleGenAiThinkingLevel.LOW);
        // Spring AI 2.0.1 initializes temperature=0.7 and topP=1.0 in its constructor.
        var sdkDefaults = GoogleGenAiChatOptions.builder().build();
        assertThat(sdkDefaults.getTemperature()).isEqualTo(0.7);
        assertThat(initial.getTemperature()).isEqualTo(sdkDefaults.getTemperature());
        assertThat(repair.getTemperature()).isEqualTo(sdkDefaults.getTemperature());
        assertThat(initial.getTopP()).isEqualTo(1.0);
        assertThat(repair.getTopP()).isEqualTo(1.0);
        assertThat(initial.getMaxOutputTokens()).isEqualTo(4096);
        assertThat(repair.getMaxOutputTokens()).isEqualTo(4096);
        // Different model defaults do not replace the non-null request options.
        var modelDefaults = GoogleGenAiChatOptions.builder().model("fixture-model-default")
                .temperature(0.2).build();
        var initialWire = GoogleGenAiRequestTestSupport.request(captured.getAllValues().get(0), modelDefaults).config();
        var repairWire = GoogleGenAiRequestTestSupport.request(captured.getAllValues().get(1), modelDefaults).config();
        assertThat(initialWire.temperature()).contains(0.7f);
        assertThat(repairWire.temperature()).contains(0.7f);
        assertThat(initialWire.maxOutputTokens()).contains(4096);
        assertThat(repairWire.maxOutputTokens()).contains(4096);
        assertThat(initialWire.thinkingConfig()).isEqualTo(repairWire.thinkingConfig());
        assertThat(repairWire.thinkingConfig()).hasValueSatisfying(config ->
                assertThat(config.thinkingLevel()).hasValueSatisfying(level ->
                        assertThat(level.toString()).isEqualTo("LOW")));
        assertThat(initial.getResponseSchema()).contains("fullySupported");
        assertThat(repair.getResponseSchema()).isNull();
        var actualSettings = GoldenAiQualification.geminiGenerationInputs(initial, repair);
        var identity = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model");
        assertThat(identity.inputs()).containsAllEntriesOf(actualSettings)
                .containsEntry("generation.initial.thinkingLevel", "explicit:LOW")
                .containsEntry("generation.repair.thinkingLevel", "explicit:LOW")
                .containsEntry("generation.initial.maxOutputTokens", "explicit:4096")
                .containsEntry("generation.repair.maxOutputTokens", "explicit:4096")
                .containsEntry("generation.initial.temperature", "explicit:0.7")
                .containsEntry("generation.repair.temperature", "explicit:0.7")
                .containsEntry("generation.initial.temperatureSdkDefault", "explicit:0.7")
                .containsEntry("generation.repair.temperatureSdkDefault", "explicit:0.7")
                .containsEntry("generation.initial.temperatureOrigin", "matches-sdk-initialized-default")
                .containsEntry("generation.repair.temperatureOrigin", "matches-sdk-initialized-default")
                .containsEntry("generation.initial.topP", "explicit:1.0")
                .containsEntry("generation.repair.topP", "explicit:1.0");
        assertThat(identity.inputs().get("generation.defaultsLimitation"))
                .contains("effective values are not established");

        var changedInitial = GoogleGenAiChatOptions.builder().model(initial.getModel())
                .maxOutputTokens(initial.getMaxOutputTokens()).responseMimeType(initial.getResponseMimeType())
                .responseSchema(initial.getResponseSchema()).thinkingLevel(GoogleGenAiThinkingLevel.LOW)
                .temperature(0.25).build();
        var changedInputs = new TreeMap<>(identity.inputs());
        changedInputs.putAll(GoldenAiQualification.geminiGenerationInputs(changedInitial, repair));
        var changedIdentity = GoldenAiQualification.identity(changedInputs);
        assertThat(changedIdentity.fingerprint()).isNotEqualTo(identity.fingerprint());
        assertThat(changedIdentity.inputs()).containsEntry("generation.initial.thinkingLevel", "explicit:LOW")
                .containsEntry("generation.initial.temperature", "explicit:0.25")
                .containsEntry("generation.initial.temperatureOrigin", "request-option-override");
        var review = new GoldenAiQualification.Review("SEC-002", identity, "fixture-output", PASS, PASS,
                "fixture-reviewer", "2026-11-04", "Synthetic approval", "fixture/report.json", List.of(), null);
        assertThat(GoldenAiQualification.review("SEC-002", changedIdentity, "fixture-output", PASS,
                new GoldenAiQualification.ReviewFile(List.of(review), null)).qualificationStatus()).isEqualTo(PENDING);
        // Temperature alone must invalidate approval on either stage; a thinking
        // change must not hide a missing temperature field in the identity.
        for (boolean changeRepair : List.of(false, true)) {
            var settings = changeRepair
                    ? GoldenAiQualification.geminiGenerationInputs(initial, withTemperature(repair, 0.25))
                    : GoldenAiQualification.geminiGenerationInputs(withTemperature(initial, 0.25), repair);
            var inputs = new TreeMap<>(identity.inputs());
            inputs.putAll(settings);
            var temperatureIdentity = GoldenAiQualification.identity(inputs);
            assertThat(temperatureIdentity.fingerprint()).isNotEqualTo(identity.fingerprint());
            assertThat(GoldenAiQualification.review("SEC-002", temperatureIdentity, "fixture-output", PASS,
                    new GoldenAiQualification.ReviewFile(List.of(review), null)).qualificationStatus()).isEqualTo(PENDING);
        }
    }

    private static GoogleGenAiChatOptions withTemperature(GoogleGenAiChatOptions options, double temperature) {
        var builder = GoogleGenAiChatOptions.builder().model(options.getModel())
                .maxOutputTokens(options.getMaxOutputTokens()).responseMimeType(options.getResponseMimeType())
                .responseSchema(options.getResponseSchema()).temperature(temperature);
        if (options.getThinkingLevel() != null) builder.thinkingLevel(options.getThinkingLevel());
        return builder.build();
    }

    private static ChatResponse response(String text) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))));
    }
}
