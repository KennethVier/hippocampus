package com.hippocampus.ai.evaluation;

import static com.hippocampus.ai.evaluation.Phase9AnatomyCases.*;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.google.genai.Client;
import com.google.genai.types.HttpOptions;
import com.google.genai.types.HttpRetryOptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.ai.google.genai.BoundedFigureQualificationModel;
import tools.jackson.databind.ObjectMapper;

import com.hippocampus.ai.application.provider.ProviderExecutionResult;
import com.hippocampus.ai.application.validation.AiOutputValidator;
import com.hippocampus.ai.domain.VisualIdentificationResult;
import com.hippocampus.ai.infrastructure.provider.gemini.GeminiProviderAdapter;
import com.hippocampus.ai.infrastructure.validation.JacksonAiStructuredOutputDecoder;

class Phase9VisualQualificationRunner {
    static final int LIMIT = 5;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    @EnabledIfEnvironmentVariable(named="P9_LIVE_GEMINI", matches="gemini-3[.]6-flash/V2/5", disabledReason="Requires separate paid-call authorization")
    void collect() throws Exception {
        var figures = figures();
        var probes = probes(figures);
        if (probes.size() != LIMIT) throw new IllegalStateException("Qualification plan changed");
        var key = System.getenv("GEMINI_API_KEY");
        if (key == null || key.isBlank()) throw new IllegalArgumentException("Missing GEMINI_API_KEY");
        Path report = Path.of("target/phase9-visual-qualification-v2.jsonl");
        // Reserve this run before transport. A partial report prevents an accidental second paid run.
        Files.createFile(report);
        append(report, Map.of("started", Instant.now().toString(), "provider", "GEMINI", "requestedModel", MODEL,
                "contract", CONTRACT.toString(), "limit", LIMIT, "fixtures", HASHES, "rubric", "anatomy-semantic-v2"));
        for (var f : figures) {
            for (String target : List.of(TRI, MIT)) {
                append(report, Map.of("stage", "offline-preflight", "figure", f.name(), "target", target,
                        "eligible", preflight(f, target), "requests", 0));
            }
        }
        var http = HttpOptions.builder().baseUrl("https://generativelanguage.googleapis.com/")
                .apiVersion("v1beta").timeout(90_000).retryOptions(HttpRetryOptions.builder().attempts(1).build()).build();
        try (var client = Client.builder().vertexAI(false).apiKey(key).httpOptions(http).build()) {
            var model = new BoundedFigureQualificationModel(client, MODEL, LIMIT);
            var adapter = new GeminiProviderAdapter(model);
            boolean allContractsPassed = true;
            for (Probe probe : probes) {
                var prompt = probe.request().promptContext();
                var run = new LinkedHashMap<String,Object>();
                run.put("figure", probe.figure().name());
                run.put("page", probe.figure().page());
                run.put("expected", probe.reject() ? "EMPTY_OBJECT" : "IDENTIFICATION");
                run.put("input", probe.input());
                run.put("sources", prompt.includedSources());
                run.put("systemSha256", hash(prompt.systemPrompt().getBytes(StandardCharsets.UTF_8)));
                run.put("taskSha256", hash(prompt.taskPrompt().getBytes(StandardCharsets.UTF_8)));
                append(report, Map.of("stage", "attempt", "probe", run));
                try {
                    var result = adapter.execute(probe.request());
                    run.put("returnedModel", model.returnedModel());
                    run.put("usage", result.usage());
                    run.put("finish", result.finishReason().orElse("UNKNOWN"));
                    run.put("rawOutput", result.rawContent());
                    if (!MODEL.equals(model.returnedModel())) throw new IllegalStateException("Unverified provider model identity");
                    boolean accepted = result.finishReason().filter("STOP"::equalsIgnoreCase).isPresent()
                            && accepts(probe, result);
                    run.put("contractPassed", accepted);
                    allContractsPassed &= accepted;
                    append(report, Map.of("stage", "response", "probe", run));
                } catch (RuntimeException failure) {
                    run.put("failureType", failure.getClass().getSimpleName());
                    append(report, Map.of("stage", "aborted", "probe", run));
                    throw failure;
                }
            }
            append(report, Map.of("allContractChecksPassed", allContractsPassed, "semanticReview", "PENDING"));
            if (!allContractsPassed) throw new AssertionError("Qualification contract failure; see retained report");
        }
    }

    static boolean accepts(Probe probe, ProviderExecutionResult response) {
        if (response.providerId() != probe.request().target().providerId() || !MODEL.equals(response.modelId())) return false;
        try {
            if (probe.reject()) {
                var node = JSON.readTree(response.rawContent());
                return node != null && node.isObject() && node.isEmpty()
                        && response.rawContent().strip().matches("\\{\\s*}");
            }
            var validator = new AiOutputValidator(new JacksonAiStructuredOutputDecoder());
            var output = (VisualIdentificationResult)validator.validate(response, CONTRACT.outputContract(), probe.input(),
                    CONTRACT.taskPromptId()).result();
            return output.sourceReferences().equals(List.of(probe.figure().chunk().toString()));
        } catch (IllegalArgumentException | com.hippocampus.ai.application.validation.AiSchemaValidationException
                | tools.jackson.core.JacksonException invalid) {
            return false;
        }
    }

    private static void append(Path report, Map<String,?> row) throws Exception {
        Files.writeString(report, JSON.writeValueAsString(row) + "\n", StandardOpenOption.APPEND);
    }
}
