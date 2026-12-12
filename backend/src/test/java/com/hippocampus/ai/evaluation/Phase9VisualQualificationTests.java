package com.hippocampus.ai.evaluation;

import static com.hippocampus.ai.evaluation.Phase9AnatomyCases.*;
import static org.assertj.core.api.Assertions.assertThat;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.hippocampus.ai.application.prompt.PromptTokenBudget;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import com.hippocampus.ai.application.provider.*;
import com.hippocampus.ai.application.routing.ProviderId;
import com.hippocampus.ai.domain.*;

class Phase9VisualQualificationTests {
    @Test
    void pinsOriginalsPreflightsEveryTargetAndBuildsFiveBoundedRequests() throws Exception {
        var figures = figures();
        assertThat(figures).hasSize(5);
        var probes = probes(figures);
        assertThat(probes).hasSize(Phase9VisualQualificationRunner.LIMIT);
        assertThat(probes.stream().filter(Probe::reject).map(p -> p.figure().name()))
                .containsExactly("mitral", "tooth", "degraded");
        for (var probe : probes) {
            var request = probe.request();
            assertThat(request.promptContext().taskPrompt()).doesNotContain(probe.figure().relationship(), probe.figure().caption());
            assertThat(request.promptContext().reservedOutputTokens()).isEqualTo(3072);
            assertThat(request.target().modelId()).isEqualTo("gemini-3.6-flash");
            assertThat(request.target().multimodalContract()).contains(CONTRACT);
            assertThat(request.sourceImage().orElseThrow().bytes()).isEqualTo(probe.figure().png());
            assertThat(request.promptContext().includedSources()).singleElement()
                    .satisfies(s -> assertThat(s.chunkId()).isEqualTo(probe.figure().chunk()));
            assertThat(Phase9VisualQualificationRunner.accepts(probe, result("{}"))).isEqualTo(probe.reject());
            assertThat(Phase9VisualQualificationRunner.accepts(probe, result("{} garbage"))).isFalse();
        }
    }

    @Test
    void requiresExactProvenanceAndRejectsAnActivityOnChallengeImages() throws Exception {
        var probes = probes(figures());
        var p = probes.getFirst();
        var i = p.input();
        var output = new VisualIdentificationResult(i.learningObjective(), i.targetConcept(), i.difficulty(),
                i.visualId(), i.sourceReferenceId(), VisualIdentificationResult.NEUTRAL_STEM,
                List.of(new QuestionOption("A", TRI), new QuestionOption("B", MIT)), "A", TRI,
                "Three leaflets meet at the right atrioventricular opening.", List.of(p.figure().chunk().toString()), List.of());
        var raw = new ObjectMapper().writeValueAsString(output);
        assertThat(Phase9VisualQualificationRunner.accepts(p, result(raw))).isTrue();
        assertThat(Phase9VisualQualificationRunner.accepts(p, result(raw.replace(p.figure().chunk().toString(), id("other").toString())))).isFalse();
        var otherModel = new ProviderExecutionResult(ProviderId.GEMINI, "other-model", raw, ProviderUsage.NONE, Duration.ZERO);
        assertThat(Phase9VisualQualificationRunner.accepts(p, otherModel)).isFalse();
        for (var challenge : probes.stream().filter(Probe::reject).toList()) {
            assertThat(Phase9VisualQualificationRunner.accepts(challenge, result(raw))).isFalse();
        }
    }

    @Test
    void rejectsCapturedV1FailuresAndIsolatesEachDisclosure() throws Exception {
        var report = ROOT.resolve("qualification-v1.jsonl");
        assertThat(hash(java.nio.file.Files.readAllBytes(report)))
                .isEqualTo("f65c85588aebcaee5635cc47b65af55c68eeebf5f6386da89457effa22515e50");
        var json = new ObjectMapper();
        var positives = probes(figures()).stream().filter(p -> !p.reject()).toList();
        int tested = 0;
        for (String line : java.nio.file.Files.readAllLines(report)) {
            var row = json.readTree(line);
            if (!row.path("stage").asString("").equals("response") || tested == 2) continue;
            var recorded = row.get("probe");
            var probe = positives.get(tested++);
            String raw = recorded.get("rawOutput").asString();
            assertThat(Phase9VisualQualificationRunner.accepts(probe, result(raw))).isFalse();
            if (probe.target().equals(TRI)) {
                assertThat(recorded.get("finish").asString()).isEqualTo("MAX_TOKENS");
                assertThat(raw).contains("three-leaflet configuration");
                continue;
            }
            var output = (tools.jackson.databind.node.ObjectNode) json.readTree(raw);
            output.put("question", VisualIdentificationResult.NEUTRAL_STEM);
            assertThat(Phase9VisualQualificationRunner.accepts(probe, result(output.toString()))).isFalse();
            var options = (tools.jackson.databind.node.ArrayNode) output.get("options");
            options.remove(3);
            options.remove(2);
            String corrected = output.toString();
            assertThat(Phase9VisualQualificationRunner.accepts(probe, result(corrected))).isTrue();
            for (String feature : List.of("three-leaflet configuration", "two-leaflet arrangement")) {
                output.put("question", "Which structure is represented by the " + feature + " shown?");
                assertThat(Phase9VisualQualificationRunner.accepts(probe, result(output.toString()))).isFalse();
            }
            var truncated = new ProviderExecutionResult(ProviderId.GEMINI, MODEL, corrected, ProviderUsage.NONE,
                    Duration.ZERO, 0, 1, java.util.Optional.of("MAX_TOKENS"));
            assertThat(Phase9VisualQualificationRunner.accepts(probe, truncated)).isFalse();
        }
        assertThat(tested).isEqualTo(2);
    }

    @Test
    void rejectsInsufficientRuntimeLimitsAndCapsLargerBudgetsAtTheQualifiedValues() throws Exception {
        var figure = figures().getFirst();
        for (var budget : List.of(new PromptTokenBudget(9727, 3072), new PromptTokenBudget(24000, 3071),
                new PromptTokenBudget(9728, 4096))) {
            assertThatThrownBy(() -> probe(figure, TRI, false, budget))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Configured budget cannot support VISUAL_IDENTIFICATION_V2");
        }
        var runtime = probe(figure, TRI, false, new PromptTokenBudget(24000, 4096));
        assertThat(runtime.request().promptContext()).isEqualTo(probes(figures()).getFirst().request().promptContext());
    }

    private static ProviderExecutionResult result(String json) {
        return new ProviderExecutionResult(ProviderId.GEMINI, MODEL, json, ProviderUsage.NONE, Duration.ZERO, 0, 1, java.util.Optional.of("STOP"));
    }
}
