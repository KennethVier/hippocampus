package com.hippocampus.ai.evaluation;

import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.prompt.PromptContext;
import com.hippocampus.ai.application.provider.ProviderExecutionRequest;
import com.hippocampus.ai.application.routing.ProviderId;
import com.hippocampus.ai.application.routing.ProviderRoute;
import com.hippocampus.ai.domain.AiOutputContract;
import com.hippocampus.ai.domain.AiTaskType;
import com.hippocampus.ai.infrastructure.provider.gemini.GeminiProviderAdapter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.springframework.ai.google.genai.GoogleGenAiChatOptions;

/** Test-only, attributable review evidence. Never consumed by runtime routing. */
final class GoldenAiQualification {
    // V7's semantic evaluator calls WristDropRelations; its dataset is self-contained.
    // Runner/loader/approval code and pom remain in the common manifest below; all
    // production AI code (including provider options, contracts and repair) is hashed.
    // Include the external domain contracts used to construct/validate synthetic
    // evidence and authorize references, rather than hashing unrelated infrastructure.
    private static final List<String> V7_DEPENDENCIES = List.of(
            "src/test/java/com/hippocampus/ai/evaluation/P709QualificationCandidate.java",
            "src/test/java/com/hippocampus/ai/evaluation/P709QualificationEvidence.java",
            "src/test/java/org/springframework/ai/google/genai/P709GoogleGenAiChatModel.java",
            "src/test/java/com/hippocampus/ai/evaluation/GoldenAiSemanticEvaluator.java",
            "src/test/java/com/hippocampus/ai/evaluation/WristDropRelations.java",
            "src/test/java/com/hippocampus/ai/evaluation/GoldenAiDataset.java",
            "src/test/resources/ai/golden/v7/response-evaluation-cases.json",
            "src/test/resources/ai/golden/v2/explanation-cases.json",
            "src/test/resources/ai/golden/v2/question-generation-cases.json",
            "src/main/java/com/hippocampus/identity/domain/AuthenticatedUser.java",
            "src/main/java/com/hippocampus/identity/port/CurrentUser.java",
            "src/main/java/com/hippocampus/rag/domain/GroundingMode.java",
            "src/main/java/com/hippocampus/rag/domain/RetrievalQuality.java",
            "src/main/java/com/hippocampus/rag/domain/RetrievalDiagnostics.java",
            "src/main/java/com/hippocampus/rag/domain/EvidencePackage.java",
            "src/main/java/com/hippocampus/rag/domain/EvidenceChunk.java",
            "src/main/java/com/hippocampus/rag/domain/EvidenceVisual.java",
            "src/main/java/com/hippocampus/rag/domain/EvidenceSourceReference.java",
            "src/main/java/com/hippocampus/rag/domain/EvidenceReferenceKind.java",
            "src/main/java/com/hippocampus/rag/domain/EvidenceLimitation.java",
            "src/main/java/com/hippocampus/rag/domain/EvidenceLimitationCode.java",
            "src/main/java/com/hippocampus/materials/domain/ChunkSourceTarget.java",
            "src/main/java/com/hippocampus/materials/domain/SourceReferenceTarget.java",
            "src/main/java/com/hippocampus/materials/domain/SourceReference.java",
            "src/main/java/com/hippocampus/materials/port/SourceReferenceRepository.java",
            "src/main/java/com/hippocampus/materials/port/SourceReferenceSeed.java");

    enum Status { PASS, FAIL, PENDING, NOT_RUN }

    record Identity(String version, Map<String, String> inputs, String fingerprint) {}
    record Review(String caseId, Identity qualificationIdentity, String outputIdentity,
                  Status contractStatus, Status semanticReviewStatus, String reviewer,
                  String reviewDate, String rationale, String artifactReference,
                  List<String> priorReviews, String adjudication) {}
    record Acceptance(Identity qualificationIdentity, Status curatedRegressionStatus,
                      String curatedRegressionArtifact, Status releaseGateStatus,
                      String reviewer, String reviewDate, String rationale,
                      String artifactReference) {}
    record ReviewFile(List<Review> cases, Acceptance acceptance) {}
    record Outcome(Status semanticReviewStatus, Status qualificationStatus,
                   String semanticReviewRationale, Review reviewEvidence) {}

    static Identity identity(Map<String, String> inputs) {
        Map<String, String> ordered = new TreeMap<>(inputs);
        return new Identity("P7-09-layered-v1", Map.copyOf(ordered),
                hash(new ObjectMapper().writeValueAsBytes(ordered)));
    }

    static Identity currentIdentity(String provider, String model) throws IOException {
        return currentIdentity(provider, model, PromptId.RESPONSE_EVALUATION_V9);
    }

    static Identity currentIdentity(String provider, String model, PromptId responsePrompt) throws IOException {
        return currentIdentity(provider, model, responsePrompt, responsePrompt == PromptId.RESPONSE_EVALUATION_V9 ? "v7" : GoldenAiDatasetLoader.VERSION);
    }

    static Identity currentIdentity(String provider, String model, PromptId responsePrompt,
                                    String datasetVersion) throws IOException {
        Path backend = Files.isDirectory(Path.of("src/main/java")) ? Path.of(".") : Path.of("backend");
        return currentIdentity(provider, model, responsePrompt, datasetVersion, backend);
    }

    // Isolated source roots let regressions change actual manifest files without editing the checkout.
    static Identity currentIdentity(String provider, String model, PromptId responsePrompt,
                                    String datasetVersion, Path backend) throws IOException {
        GoldenAiLiveEvaluationRunner.responseEvaluationPrompt(responsePrompt.name());
        if (!Set.of("v5", "v6", "v7").contains(datasetVersion)) {
            throw new IllegalArgumentException("unsupported qualification rubric version: " + datasetVersion);
        }
        Map<String, String> inputs = new TreeMap<>();
        inputs.put("datasetRubric", datasetVersion + " (v2 base + v4 rubric + v5 input contract"
                + (datasetVersion.equals("v6") ? " + v6 rubric override)" : ")"));
        if (datasetVersion.equals("v7")) {
            if (responsePrompt != PromptId.RESPONSE_EVALUATION_V9) {
                throw new IllegalArgumentException("Binary v7 requires the V9 prompt");
            }
            inputs.put("datasetRubric", "v7 (self-contained binary response-evaluation rubric)");
            for (String dependency : V7_DEPENDENCIES) {
                inputs.put(dependency, hash(Files.readAllBytes(backend.resolve(dependency))));
            }
        }
        inputs.put("provider", provider);
        inputs.put("model", model);
        inputs.put("prompt", responsePrompt.name());
        inputs.put("repairPrompt", "STRUCTURED_OUTPUT_REPAIR_V1");
        inputs.put("contract", "RESPONSE_EVALUATION");
        inputs.put("route", "single configured candidate; no fallback; LATENCY_THEN_COST");
        inputs.put("budgets", "context=131072; output=2048");
        inputs.put("generation", "production adapter settings; Gemini LOW; SDK defaults identified by pom");
        if (datasetVersion.equals("v7")) {
            // Preserve historical v5/v6 inputs. V7 describes the actual adapter options
            // for initial generation and repair independently, without asserting defaults.
            inputs.put("budgets", "context=" + GoldenAiLiveEvaluationRunner.V9_PROMPT_BUDGET.maxContextTokens()
                    + "; output=" + GoldenAiLiveEvaluationRunner.V9_PROMPT_BUDGET.reservedOutputTokens());
            inputs.put("generation", "production adapter request options; SDK dependencies identified by pom");
            inputs.put("generation.defaultsLimitation",
                    "Omitted options use SDK/provider defaults; their effective values are not established and may vary.");
            if (provider.equals("GEMINI")) {
                var initial = GeminiProviderAdapter.requestOptions(settingsRequest(model, AiTaskType.RESPONSE_EVALUATION, responsePrompt));
                var repair = GeminiProviderAdapter.requestOptions(settingsRequest(model, AiTaskType.STRUCTURED_OUTPUT_REPAIR,
                        PromptId.STRUCTURED_OUTPUT_REPAIR_V1));
                if (model.equals(P709QualificationCandidate.MODEL)) {
                    inputs.put("generation", "P7-09-only 3.6 candidate; deprecated sampling parameters removed immediately before SDK transport");
                    inputs.put("generation.samplingLimitation", "Provider ignores deprecated sampling parameters; no effective temperature/topP/topK claimed");
                }
                inputs.putAll(geminiGenerationInputs(
                        initial, repair));
                if (model.equals(P709QualificationCandidate.MODEL)) for (String stage : List.of("initial", "repair")) {
                    for (String field : List.of("temperature", "topP", "topK")) {
                        inputs.put("generation." + stage + "." + field, "omitted/provider-default");
                        inputs.put("generation." + stage + "." + field + "Origin", "removed-before-sdk-transport");
                    }
                }
                inputs.put("qualification.execution", "sequential; request-manager attempts=1; Spring retries=0; SDK attempts=1; same-target repair<=1; timeout=3m");
                inputs.put("qualification.capture", "P709 checkpoint-v1; exact application-visible generation text and provider metadata; no HTTP envelope; separately attested report SHA-256");
            }
        }
        inputs.put("grounding", "loader-resolved synthetic " + datasetVersion + " sources and modes; runner source-reference mapping");
        if (datasetVersion.equals("v7")) {
            inputs.put("grounding", "response evaluation: production GENERAL_KNOWLEDGE, no source evidence, INSUFFICIENT_EVIDENCE; other tasks retain synthetic sources");
        }
        // Repository-owned source/configuration only: never rendered prompts, environment secrets,
        // unrestricted learner payloads, or provider requests. Conservative invalidation is intentional.
        Path ai = backend.resolve("src/main/java/com/hippocampus/ai");
        try (var paths = Files.walk(ai)) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                inputs.put("code:" + ai.relativize(path).toString().replace('\\', '/'), hash(Files.readAllBytes(path)));
            }
        }
        for (String file : List.of("pom.xml",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiLiveEvaluationRunner.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiQualification.java",
                "src/test/java/com/hippocampus/ai/evaluation/GoldenAiDatasetLoader.java",
                "src/test/resources/ai/golden/v2/response-evaluation-cases.json",
                "src/test/resources/ai/golden/v4/response-evaluation-rubric-overrides.json",
                "src/test/resources/ai/golden/v5/response-evaluation-input-contract.json")) {
            if (datasetVersion.equals("v7") && file.startsWith("src/test/resources/ai/golden/")) continue;
            inputs.put(file, hash(Files.readAllBytes(backend.resolve(file))));
        }
        if (datasetVersion.equals("v6")) {
            String file = "src/test/resources/ai/golden/v6/response-evaluation-rubric-overrides.json";
            inputs.put(file, hash(Files.readAllBytes(backend.resolve(file))));
        }
        if (inputs.keySet().stream().noneMatch(key -> key.startsWith("code:"))) {
            throw new IllegalStateException("qualification source identity unavailable");
        }
        return identity(inputs);
    }

    private static ProviderExecutionRequest settingsRequest(String model, AiTaskType task, PromptId prompt) {
        return new ProviderExecutionRequest(task, AiOutputContract.RESPONSE_EVALUATION,
                new PromptContext(PromptId.HIPPOCAMPUS_SYSTEM_V1, prompt,
                        "Qualification options only", "Qualification options only", 0,
                        GoldenAiLiveEvaluationRunner.V9_PROMPT_BUDGET.reservedOutputTokens(), List.of()),
                new ProviderRoute.Target(ProviderId.GEMINI, model));
    }

    static Map<String, String> geminiGenerationInputs(GoogleGenAiChatOptions initial, GoogleGenAiChatOptions repair) {
        Map<String, String> inputs = new TreeMap<>();
        addGeminiOptions(inputs, "generation.initial.", initial);
        addGeminiOptions(inputs, "generation.repair.", repair);
        return Map.copyOf(inputs);
    }

    private static void addGeminiOptions(Map<String, String> inputs, String prefix, GoogleGenAiChatOptions options) {
        GoogleGenAiChatOptions sdkDefaults = GoogleGenAiChatOptions.builder().build();
        inputs.put(prefix + "model", explicitOption(options.getModel()));
        inputs.put(prefix + "maxOutputTokens", explicitOption(options.getMaxOutputTokens()));
        inputs.put(prefix + "thinkingLevel", explicitOption(options.getThinkingLevel()));
        inputs.put(prefix + "temperature", explicitOption(options.getTemperature()));
        inputs.put(prefix + "temperatureSdkDefault", explicitOption(sdkDefaults.getTemperature()));
        inputs.put(prefix + "temperatureOrigin", optionOrigin(options.getTemperature(), sdkDefaults.getTemperature()));
        inputs.put(prefix + "topP", explicitOption(options.getTopP()));
        inputs.put(prefix + "topPOrigin", optionOrigin(options.getTopP(), sdkDefaults.getTopP()));
        inputs.put(prefix + "topK", explicitOption(options.getTopK()));
        inputs.put(prefix + "responseMimeType", explicitOption(options.getResponseMimeType()));
        // Qualification identifies schema values, not Map iteration/JSON property order.
        // Reuse output canonicalization; never modify the provider's request schema.
        inputs.put(prefix + "responseSchema", options.getResponseSchema() == null
                ? "omitted/provider-default" : "explicit:sha256:" + hash(canonical(
                        new ObjectMapper().readTree(options.getResponseSchema())).getBytes(StandardCharsets.UTF_8)));
    }

    private static String optionOrigin(Object value, Object sdkDefault) {
        if (value == null) return "omitted/provider-default";
        // A value match is not proof of a setter's provenance. The hashed adapter
        // supplies no temperature/top-P override; the SDK constructor initializes them.
        return java.util.Objects.equals(value, sdkDefault)
                ? "matches-sdk-initialized-default" : "request-option-override";
    }

    // "explicit" describes a populated request option, including SDK-initialized
    // values that the chat model writes into GenerateContentConfig, not an app setter.
    private static String explicitOption(Object value) {
        return value == null ? "omitted/provider-default"
                : "explicit:" + (value instanceof Enum<?> option ? option.name() : value);
    }

    static String outputIdentity(Object validatedOutput) {
        // Only the validated qualification output retained in the report; canonical property order.
        return hash(canonical(new ObjectMapper().valueToTree(validatedOutput)).getBytes(StandardCharsets.UTF_8));
    }

    private static String canonical(JsonNode node) {
        if (node.isObject()) {
            Map<String, String> fields = new TreeMap<>();
            node.properties().forEach(entry -> fields.put(entry.getKey(), canonical(entry.getValue())));
            return "{" + fields.entrySet().stream().map(entry ->
                    new ObjectMapper().writeValueAsString(entry.getKey()) + ":" + entry.getValue())
                    .collect(java.util.stream.Collectors.joining(",")) + "}";
        }
        if (node.isArray()) {
            List<String> values = new ArrayList<>();
            node.forEach(value -> values.add(canonical(value)));
            return "[" + String.join(",", values) + "]";
        }
        return node.toString();
    }

    static ReviewFile read(Path path, Set<String> requiredCases) throws IOException {
        if (path == null) return new ReviewFile(List.of(), null);
        ReviewFile file = new ObjectMapper().readValue(path.toFile(), ReviewFile.class);
        validate(file, requiredCases);
        return file;
    }

    static void validate(ReviewFile file, Set<String> requiredCases) {
        if (file == null || file.cases() == null) throw new IllegalArgumentException("review cases required");
        Set<String> seen = new HashSet<>();
        for (Review review : file.cases()) {
            if (review == null || !requiredCases.contains(review.caseId()) || !seen.add(review.caseId())) {
                throw new IllegalArgumentException("unknown or duplicate review case");
            }
            requireIdentity(review.qualificationIdentity());
            requireText(review.outputIdentity());
            if (review.contractStatus() != Status.PASS || !reviewStatus(review.semanticReviewStatus())) {
                throw new IllegalArgumentException("review requires contract PASS and PASS/FAIL/PENDING review status");
            }
            requireAttribution(review.reviewer(), review.reviewDate(), review.rationale(), review.artifactReference());
            if (review.priorReviews() == null) throw new IllegalArgumentException("priorReviews required");
            if (!review.priorReviews().isEmpty()) requireText(review.adjudication());
        }
        Acceptance acceptance = file.acceptance();
        if (acceptance != null) {
            requireIdentity(acceptance.qualificationIdentity());
            if (!reviewStatus(acceptance.curatedRegressionStatus()) || !reviewStatus(acceptance.releaseGateStatus())) {
                throw new IllegalArgumentException("invalid qualification acceptance status");
            }
            requireAttribution(acceptance.reviewer(), acceptance.reviewDate(), acceptance.rationale(), acceptance.artifactReference());
            requireText(acceptance.curatedRegressionArtifact());
        }
    }

    static Outcome review(String caseId, Identity identity, String outputIdentity,
                          Status contract, ReviewFile file) {
        Review evidence = file.cases().stream().filter(r -> r.caseId().equals(caseId)).findFirst().orElse(null);
        if (contract != Status.PASS) return new Outcome(Status.PENDING, Status.FAIL, "Production contract did not pass", evidence);
        if (evidence == null) return new Outcome(Status.PENDING, Status.PENDING, "No human review supplied", null);
        if (!identity.equals(evidence.qualificationIdentity()) || !outputIdentity.equals(evidence.outputIdentity())) {
            return new Outcome(Status.PENDING, Status.PENDING, "Stale review: qualification or output identity differs", evidence);
        }
        return new Outcome(evidence.semanticReviewStatus(), evidence.semanticReviewStatus(), evidence.rationale(), evidence);
    }

    static Status overall(List<GoldenAiLiveEvaluationRunner.ReportEntry> entries, Set<String> required,
                          Identity identity, ReviewFile file) {
        var responses = entries.stream().filter(e -> e.task().equals("RESPONSE_EVALUATION")).toList();
        if (responses.stream().anyMatch(e -> e.evidenceCollectionStatus() == Status.FAIL
                || e.qualificationStatus() == Status.FAIL)) return Status.FAIL;
        Acceptance acceptance = file.acceptance();
        boolean current = acceptance != null && identity.equals(acceptance.qualificationIdentity());
        if (current && (acceptance.curatedRegressionStatus() == Status.FAIL || acceptance.releaseGateStatus() == Status.FAIL)) return Status.FAIL;
        if (!responses.stream().map(GoldenAiLiveEvaluationRunner.ReportEntry::caseId).collect(java.util.stream.Collectors.toSet()).equals(required)
                || responses.size() != required.size()
                || responses.stream().anyMatch(e -> !identity.equals(e.qualificationIdentity()))
                || responses.stream().anyMatch(e -> e.semanticReviewStatus() != Status.PASS)
                || !current || acceptance.curatedRegressionStatus() != Status.PASS
                || acceptance.releaseGateStatus() != Status.PASS) return Status.PENDING;
        return Status.PASS;
    }

    private static boolean reviewStatus(Status value) {
        return value == Status.PASS || value == Status.FAIL || value == Status.PENDING;
    }
    private static void requireIdentity(Identity value) {
        if (value == null || !identity(value.inputs()).equals(value)) throw new IllegalArgumentException("invalid qualification identity");
    }
    private static void requireAttribution(String reviewer, String date, String rationale, String artifact) {
        requireText(reviewer); requireText(rationale); requireText(artifact);
        LocalDate.parse(date);
    }
    private static void requireText(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("incomplete review evidence");
    }
    private static String hash(byte[] bytes) {
        try {
            return java.util.HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
