package com.hippocampus.ai.evaluation;

import static com.hippocampus.ai.evaluation.GoldenAiQualification.Status.*;
import static org.assertj.core.api.Assertions.assertThat;

import com.hippocampus.ai.application.prompt.PromptId;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class GoldenAiQualificationIdentityTests {
    private static final String HELPER = "src/test/java/com/hippocampus/ai/evaluation/WristDropRelations.java";

    @Test
    void identicalInputsHaveIdenticalV7AndHistoricalIdentitiesAcrossSeparateJvms(@TempDir Path logs) throws Exception {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java.exe");
        if (!Files.exists(java)) java = java.resolveSibling("java");
        String classpath = System.getProperty("surefire.test.class.path", System.getProperty("java.class.path"));
        JsonNode expected = new ObjectMapper().valueToTree(IdentityProbe.identities());
        for (int run = 0; run < 3; run++) {
            Path output = logs.resolve("identity-" + run + ".json");
            Process process = new ProcessBuilder(java.toString(), "-cp", classpath, IdentityProbe.class.getName())
                    .redirectErrorStream(true).redirectOutput(output.toFile()).start();
            try {
                assertThat(process.waitFor(30, TimeUnit.SECONDS)).as("offline identity JVM completed").isTrue();
                assertThat(process.exitValue()).as(Files.readString(output)).isZero();
                assertThat(new ObjectMapper().readTree(Files.readString(output))).isEqualTo(expected);
            } finally {
                if (process.isAlive()) process.destroyForcibly();
            }
        }
    }

    /** Standalone child-JVM entry point: identity construction only, never provider execution. */
    public static final class IdentityProbe {
        static Map<String, GoldenAiQualification.Identity> identities() throws Exception {
            return Map.of(
                    "v7", GoldenAiQualification.currentIdentity("GEMINI", P709QualificationCandidate.MODEL),
                    "v5", GoldenAiQualification.currentIdentity("GEMINI", "gemini-3.5-flash",
                            PromptId.RESPONSE_EVALUATION_V6, "v5"),
                    "v6", GoldenAiQualification.currentIdentity("GEMINI", "gemini-3.5-flash",
                            PromptId.RESPONSE_EVALUATION_V6, "v6"));
        }

        public static void main(String[] args) throws Exception {
            System.out.println(new ObjectMapper().writeValueAsString(identities()));
        }
    }

    @Test
    void historicalV5AndV6RetainOriginalFingerprintSemantics(@TempDir Path historicalRoot) throws Exception {
        // Frozen synthetic file bytes isolate the historical algorithm from evolving checkout hashes.
        for (String file : List.of("src/main/java/com/hippocampus/ai/Fixture.java", "pom.xml",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiLiveEvaluationRunner.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiQualification.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiDatasetLoader.java",
                "src/test/resources/ai/golden/v2/response-evaluation-cases.json",
                "src/test/resources/ai/golden/v4/response-evaluation-rubric-overrides.json",
                "src/test/resources/ai/golden/v5/response-evaluation-input-contract.json",
                "src/test/resources/ai/golden/v6/response-evaluation-rubric-overrides.json")) {
            Path target = historicalRoot.resolve(file);
            Files.createDirectories(target.getParent());
            Files.writeString(target, "historical identity fixture\n", StandardCharsets.UTF_8);
        }
        var fingerprints = Map.of(
                "v5", "73562f1b1b614aa530a7d9611917042340d3b851fbda7e4dc34bed4e99ea77e1",
                "v6", "627da2c5a966b9d1d45a0d34ad03c0af140e4599a3cc8b133af2869044210346");
        for (String version : fingerprints.keySet()) {
            var identity = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model",
                    PromptId.RESPONSE_EVALUATION_V6, version, historicalRoot);
            assertThat(identity.fingerprint()).as(version).isEqualTo(fingerprints.get(version));
            assertThat(identity.inputs()).containsEntry("generation",
                    "production adapter settings; Gemini LOW; SDK defaults identified by pom");
            assertThat(identity.inputs().keySet()).noneMatch(key -> key.startsWith("generation."));
        }
    }

    @Test
    void v7ManifestHashesActualSemanticDatasetApprovalAndEvidenceDependencies() throws Exception {
        Path backend = Files.isDirectory(Path.of("src/main/java")) ? Path.of(".") : Path.of("backend");
        var identity = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model");
        for (String dependency : List.of(HELPER,
                "src/test/java/com/hippocampus/ai/evaluation/P709QualificationEvidence.java",
                "src/test/java/com/hippocampus/ai/evaluation/P709QualificationCandidate.java",
                "src/test/java/org/springframework/ai/google/genai/P709GoogleGenAiChatModel.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiSemanticEvaluator.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiDataset.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiDatasetLoader.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiLiveEvaluationRunner.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiQualification.java",
                "src/main/java/com/hippocampus/rag/domain/EvidencePackage.java",
                "src/main/java/com/hippocampus/materials/port/SourceReferenceSeed.java",
                "src/test/resources/ai/golden/v7/response-evaluation-cases.json",
                "src/test/resources/ai/golden/v2/explanation-cases.json",
                "src/test/resources/ai/golden/v2/question-generation-cases.json",
                "pom.xml")) {
            String expected = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(backend.resolve(dependency))));
            assertThat(identity.inputs()).containsEntry(dependency, expected);
        }
        assertThat(identity.inputs()).containsKey("code:application/validation/ResponseEvaluationAggregator.java")
                .containsKey("code:infrastructure/provider/gemini/GeminiProviderAdapter.java");
    }

    @Test
    void changingOnlySemanticHelperInvalidatesV7ReviewsAndCompleteQualificationButNotHistoricalInputs(
            @TempDir Path isolatedBackend) throws Exception {
        Path backend = Files.isDirectory(Path.of("src/main/java")) ? Path.of(".") : Path.of("backend");
        var current = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model");
        var v5 = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model", PromptId.RESPONSE_EVALUATION_V6, "v5");
        var v6 = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model", PromptId.RESPONSE_EVALUATION_V6, "v6");
        for (var identity : List.of(current, v5, v6)) {
            for (String key : identity.inputs().keySet()) {
                String relative = key.startsWith("code:")
                        ? "src/main/java/com/hippocampus/ai/" + key.substring("code:".length()) : key;
                if (!relative.startsWith("src/") && !relative.equals("pom.xml")) continue;
                Path target = isolatedBackend.resolve(relative);
                Files.createDirectories(target.getParent());
                Files.copy(backend.resolve(relative), target, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            }
        }
        var before = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model",
                PromptId.RESPONSE_EVALUATION_V9, "v7", isolatedBackend);
        assertThat(before).isEqualTo(current);
        String source = Files.readString(isolatedBackend.resolve(HELPER));
        String sourceHash = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(source.getBytes(StandardCharsets.UTF_8)));
        assertThat(before.inputs()).containsEntry(HELPER, sourceHash);

        Set<String> required = new GoldenAiDatasetLoader().loadAll("v7").responseEvaluations().stream()
                .map(GoldenAiDataset.ResponseEvaluationCase::caseId).collect(Collectors.toSet());
        Object output = Map.of("evaluation", "INCORRECT", "feedback", "Synthetic identity-regression evidence");
        var reviews = required.stream().map(id -> new GoldenAiQualification.Review(id, before,
                GoldenAiQualification.outputIdentity(output), PASS, PASS, "fixture-reviewer", "2026-11-04",
                "Synthetic approval for stale-evidence regression", "fixture/run.json", List.<String>of(), null)).toList();
        var acceptance = new GoldenAiQualification.Acceptance(before, PASS, "fixture/curated.txt", PASS,
                "fixture-release-owner", "2026-11-04", "Synthetic acceptance", "fixture/acceptance.json");
        var file = new GoldenAiQualification.ReviewFile(reviews, acceptance);
        GoldenAiQualification.validate(file, required);
        var entries = required.stream().map(id -> new GoldenAiLiveEvaluationRunner.ReportEntry(
                "RESPONSE_EVALUATION", id, "qualification-model", true, List.of(), output, "Synthetic fixture",
                Map.<String, String>of(), "GEMINI", PASS, PASS, PASS, PENDING, "Pending", null, null, null, PENDING)).toList();
        var approved = entries.stream().map(entry -> GoldenAiLiveEvaluationRunner.withReview(entry, before, file)).toList();
        assertThat(GoldenAiQualification.overall(approved, required, before, file)).isEqualTo(PASS);

        String changed = source.replace("return evidence.affirmative().contains(loss())",
                "return false && evidence.affirmative().contains(loss())");
        assertThat(changed).isNotEqualTo(source);
        Files.writeString(isolatedBackend.resolve(HELPER), changed);
        var after = GoldenAiQualification.currentIdentity("GEMINI", "qualification-model",
                PromptId.RESPONSE_EVALUATION_V9, "v7", isolatedBackend);
        assertThat(after.fingerprint()).isNotEqualTo(before.fingerprint());
        assertThat(before.inputs().keySet().stream()
                .filter(key -> !before.inputs().get(key).equals(after.inputs().get(key))))
                .containsExactly(HELPER);
        var stale = entries.stream().map(entry -> GoldenAiLiveEvaluationRunner.withReview(entry, after, file)).toList();
        assertThat(stale).allSatisfy(entry -> {
            assertThat(entry.semanticReviewStatus()).isEqualTo(PENDING);
            assertThat(entry.semanticReviewRationale()).startsWith("Stale review:");
        });
        assertThat(GoldenAiQualification.overall(stale, required, after, file)).isEqualTo(PENDING);
        assertThat(GoldenAiQualification.overall(approved, required, after, file)).isEqualTo(PENDING);

        for (var historical : List.of(v5, v6)) {
            String version = historical.equals(v5) ? "v5" : "v6";
            assertThat(GoldenAiQualification.currentIdentity("GEMINI", "qualification-model",
                    PromptId.RESPONSE_EVALUATION_V6, version, isolatedBackend)).isEqualTo(historical);
            assertThat(historical.inputs()).doesNotContainKey(HELPER)
                    .containsEntry("generation", "production adapter settings; Gemini LOW; SDK defaults identified by pom");
            assertThat(historical.inputs().keySet()).noneMatch(key -> key.startsWith("generation."));
        }
    }
}
