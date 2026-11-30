package com.hippocampus.ai.evaluation;

import static com.hippocampus.ai.evaluation.GoldenAiQualification.Status.*;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.hippocampus.ai.application.prompt.*;
import com.hippocampus.ai.application.provider.ProviderExecutionRequest;
import com.hippocampus.ai.application.routing.*;
import com.hippocampus.ai.domain.*;
import com.hippocampus.ai.infrastructure.provider.gemini.GeminiProviderAdapter;
import com.hippocampus.rag.domain.GroundingMode;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.metadata.ChatResponseMetadata;
import org.springframework.ai.chat.metadata.DefaultUsage;
import org.springframework.ai.chat.model.*;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.google.genai.*;
import org.springframework.ai.google.genai.common.GoogleGenAiThinkingLevel;
import tools.jackson.databind.ObjectMapper;

class P709QualificationEvidenceTests {
    private static final String CASE = "P7-09-CORRECT-001";
    private static final String VALID = """
            {"judgments":[{"expectedConceptIndex":0,"expectedConcept":"Allows ventricular filling",
              "studentClaims":["The delay allows ventricular filling"],"fullySupported":true,
              "supportedComponents":["Allows ventricular filling"],"missingComponents":[],
              "demonstratedMisconceptions":[]}],"assessability":"EVALUABLE",
             "feedback":"The delay allows filling before contraction.","recommendedAction":"CONTINUE",
             "sourceReferences":[],"limitations":[]}
            """;
    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void recordsExactInitialRepairJudgmentsUsageAndLineageBeforeAggregation(@TempDir Path temp) throws Exception {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(response("{broken", P709QualificationCandidate.MODEL),
                response(VALID, P709QualificationCandidate.MODEL));
        var identity = identity();
        try (var capture = P709QualificationEvidence.create(temp.resolve("run"), identity, Set.of(CASE))) {
            var entry = collect(capture, model, CASE, identity);
            assertThat(entry.contractStatus()).isEqualTo(PASS);
            capture.finishRun();
            var report = report(capture, List.of(entry));
            P709QualificationEvidence.verifyComplete(capture.snapshot(), report, Set.of(CASE));
            var responses = capture.snapshot().events().stream().filter(e -> e.kind().equals("RESPONSE")).toList();
            assertThat(responses).hasSize(2);
            assertThat(responses.getFirst().data().path("outputs").get(0).path("text").asText()).isEqualTo("{broken");
            assertThat(responses.getLast().data().path("outputs").get(0).path("text").asText()).isEqualTo(VALID);
            assertThat(responses.getLast().data().path("outputs").get(0).path("judgments")).isEqualTo(JSON.readTree(VALID).path("judgments"));
            assertThat(responses.getLast().data().path("usage").path("inputTokens").asInt()).isEqualTo(10);
            assertThat(responses.getLast().parentAttemptId()).isEqualTo(responses.getFirst().attemptId());
            assertThat(responses.getLast().stage()).isEqualTo("REPAIR");
            assertThat(responses).allSatisfy(e -> assertThat(e.timestamp()).isNotBlank());
            var prompts = ArgumentCaptor.forClass(Prompt.class);
            verify(model, times(2)).call(prompts.capture());
            for (Prompt prompt : prompts.getAllValues()) {
                var options = (GoogleGenAiChatOptions) prompt.getOptions();
                // Spring restores these defaults; the qualification transport seam strips them.
                assertThat(options.getTemperature()).isEqualTo(0.7);
                assertThat(options.getTopP()).isEqualTo(1.0);
                assertThat(options.getTopK()).isNull();
                var wire = P709GoogleGenAiChatModel.withoutDeprecatedSampling(GoogleGenAiRequestTestSupport.request(prompt,
                        GoogleGenAiChatOptions.builder().build())).config();
                assertThat(wire.temperature()).isEmpty();
                assertThat(wire.topP()).isEmpty();
                assertThat(wire.topK()).isEmpty();
            }
            assertThat(((GoogleGenAiChatOptions) prompts.getAllValues().getLast().getOptions()).getThinkingLevel())
                    .isEqualTo(GoogleGenAiThinkingLevel.LOW);
        }
    }

    @Test
    void identityMismatchAndMissingReturnedIdentityCannotUseConfiguredFallback(@TempDir Path temp) throws Exception {
        for (String returned : List.of("gemini-3.5-flash", "")) {
            ChatModel model = mock(ChatModel.class);
            when(model.call(any(Prompt.class))).thenReturn(response(VALID, returned));
            try (var capture = P709QualificationEvidence.create(temp.resolve(UUID.randomUUID().toString()), identity(), Set.of(CASE))) {
                var entry = collect(capture, model, CASE, identity());
                capture.finishRun();
                assertThat(capture.snapshot().state()).isEqualTo("PARTIAL_FAILED");
                assertThat(entry.evidenceCollectionStatus()).isEqualTo(FAIL);
                assertThat(capture.snapshot().events().stream().filter(e -> e.kind().equals("RESPONSE")).findFirst().orElseThrow()
                        .data().path("returnedModel").asText()).isEqualTo(returned);
                assertThatThrownBy(() -> P709QualificationEvidence.verifyComplete(capture.snapshot(), report(capture, List.of(entry)), Set.of(CASE)))
                        .isInstanceOf(IllegalArgumentException.class);
            }
        }
    }

    @Test
    void failedAndEmptyResponsesRemainAuditableAndNoAutomaticRetryOccurs(@TempDir Path temp) throws Exception {
        for (boolean throwsError : List.of(false, true)) {
            ChatModel model = mock(ChatModel.class);
            if (throwsError) when(model.call(any(Prompt.class))).thenThrow(new IllegalStateException("private provider diagnostic"));
            else when(model.call(any(Prompt.class))).thenReturn(response("", P709QualificationCandidate.MODEL));
            try (var capture = P709QualificationEvidence.create(temp.resolve(UUID.randomUUID().toString()), identity(), Set.of(CASE))) {
                var entry = collect(capture, model, CASE, identity());
                capture.finishRun();
                assertThat(entry.evidenceCollectionStatus()).isEqualTo(FAIL);
                assertThat(capture.snapshot().state()).isEqualTo("PARTIAL_FAILED");
                assertThat(JSON.writeValueAsString(capture.snapshot())).doesNotContain("private provider diagnostic");
                assertThat(capture.snapshot().events().stream().filter(e -> e.kind().equals("ATTEMPT_FINISHED"))).hasSize(1);
                if (!throwsError) assertThat(capture.snapshot().events().stream().filter(e -> e.kind().equals("RESPONSE"))).hasSize(1);
                verify(model, times(1)).call(any(Prompt.class));
            }
        }
        assertThat(P709QualificationCandidate.httpOptions().retryOptions().orElseThrow().attempts()).contains(1);
    }

    @Test
    void twoMalformedOutputsStopAtOneRepairAndPreserveBoth(@TempDir Path temp) throws Exception {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(response("{broken", P709QualificationCandidate.MODEL));
        try (var capture = P709QualificationEvidence.create(temp.resolve("run"), identity(), Set.of(CASE))) {
            var entry = collect(capture, model, CASE, identity());
            capture.finishRun();
            assertThat(entry.contractStatus()).isEqualTo(FAIL);
            assertThat(capture.snapshot().events().stream().filter(e -> e.kind().equals("RESPONSE"))).hasSize(2);
            verify(model, times(2)).call(any(Prompt.class));
        }
    }

    @Test
    void interruptedInflightAttemptIsPreservedAndCannotBeReplayed(@TempDir Path temp) throws Exception {
        Path folder = temp.resolve("run");
        String head;
        var identity = identity();
        try (var capture = P709QualificationEvidence.create(folder, identity, Set.of(CASE))) {
            capture.startCase(CASE);
            try (var attempt = capture.startAttempt(CASE, providerRequest(false))) {
                attempt.response(response(VALID, P709QualificationCandidate.MODEL));
                // Simulated abrupt death after durable response, before completion.
            }
            head = capture.head();
            assertThat(capture.snapshot().state()).isEqualTo("INTERRUPTED");
            assertThatThrownBy(capture::finishRun).isInstanceOf(IllegalArgumentException.class);
        }
        assertThatThrownBy(() -> P709QualificationEvidence.resume(folder, identity, Set.of(CASE), head))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Interrupted");
        assertThat(Files.list(folder).filter(p -> p.toString().endsWith(".json")).count()).isEqualTo(4);
    }

    @Test
    void resumesOnlyUntouchedCasesUnderIdenticalIdentityAndAttestedCheckpoint(@TempDir Path temp) throws Exception {
        Path folder = temp.resolve("run");
        var identity = identity();
        Set<String> cases = Set.of(CASE, "P7-09-PARAPHRASE-001");
        String head;
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(response(VALID, P709QualificationCandidate.MODEL));
        try (var capture = P709QualificationEvidence.create(folder, identity, cases)) {
            collect(capture, model, CASE, identity);
            head = capture.head();
        }
        assertThatThrownBy(() -> P709QualificationEvidence.resume(folder, identity, cases, "wrong"))
                .isInstanceOf(IllegalArgumentException.class);
        try (var capture = P709QualificationEvidence.resume(folder, identity, cases, head)) {
            assertThat(capture.completedCases()).containsExactly(CASE);
            assertThatThrownBy(() -> capture.startCase(CASE)).isInstanceOf(IllegalArgumentException.class);
            collect(capture, model, "P7-09-PARAPHRASE-001", identity);
            capture.finishRun();
            assertThat(capture.snapshot().state()).isEqualTo("COMPLETE");
        }
        verify(model, times(2)).call(any(Prompt.class));
    }

    @Test
    void rejectsIncompleteTamperedDuplicateOrRelabeledRetainedEvidence(@TempDir Path temp) throws Exception {
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(response(VALID, P709QualificationCandidate.MODEL));
        try (var capture = P709QualificationEvidence.create(temp.resolve("run"), identity(), Set.of(CASE))) {
            var entry = collect(capture, model, CASE, identity());
            capture.finishRun();
            var report = report(capture, List.of(entry));
            var snapshot = capture.snapshot();
            assertThatThrownBy(() -> P709QualificationEvidence.verifyComplete(null, report, Set.of(CASE))).isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> P709QualificationEvidence.verifyComplete(snapshot, report(capture, List.of()), Set.of(CASE)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> P709QualificationEvidence.verifyComplete(snapshot, report(capture, List.of(entry, entry)), Set.of(CASE)))
                    .isInstanceOf(IllegalArgumentException.class);
            var tampered = new ArrayList<>(snapshot.events());
            var response = tampered.stream().filter(e -> e.kind().equals("RESPONSE")).findFirst().orElseThrow();
            var data = response.data().deepCopy();
            ((tools.jackson.databind.node.ObjectNode) data).put("returnedModel", "other");
            tampered.set(response.sequence(), new P709QualificationEvidence.Event(response.sequence(), response.kind(), response.caseId(),
                    response.attemptId(), response.stage(), response.parentAttemptId(), response.timestamp(), data, response.previous(), response.digest()));
            var duplicate = new ArrayList<>(snapshot.events()); duplicate.add(response);
            for (var events : List.of(tampered, duplicate, snapshot.events().subList(0, snapshot.events().size() - 1))) {
                var altered = new P709QualificationEvidence.Snapshot(snapshot.runId(), snapshot.identity(), snapshot.requiredCases(),
                        snapshot.state(), events, snapshot.head());
                assertThatThrownBy(() -> P709QualificationEvidence.verifyComplete(altered, report, Set.of(CASE))).isInstanceOf(IllegalArgumentException.class);
            }
            var reviews = new GoldenAiQualification.ReviewFile(List.of(), null);
            assertThat(GoldenAiLiveEvaluationRunner.reviewRetainedReport(report, identity(), reviews, Set.of(CASE)).qualificationStatus()).isEqualTo(PENDING);
            var missing = new GoldenAiLiveEvaluationRunner.EvaluationReport(report.runId(), "v7", "GEMINI", P709QualificationCandidate.MODEL,
                    PASS, PENDING, identity(), null, List.of(entry));
            assertThatThrownBy(() -> GoldenAiLiveEvaluationRunner.reviewRetainedReport(missing, identity(), reviews, Set.of(CASE)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThatThrownBy(() -> GoldenAiLiveEvaluationRunner.reviewRetainedReport(report,
                    GoldenAiQualification.identity(Map.of("model", "other")), reviews, Set.of(CASE)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void duplicateAttemptsAndExtraRepairAreRejectedBeforeInvocation(@TempDir Path temp) throws Exception {
        try (var capture = P709QualificationEvidence.create(temp.resolve("run"), identity(), Set.of(CASE))) {
            capture.startCase(CASE);
            try (var first = capture.startAttempt(CASE, providerRequest(false))) {
                first.response(response("{broken", P709QualificationCandidate.MODEL)); first.finish(null);
            }
            assertThatThrownBy(() -> capture.startAttempt(CASE, providerRequest(false))).isInstanceOf(IllegalArgumentException.class);
            try (var repair = capture.startAttempt(CASE, providerRequest(true))) {
                repair.response(response(VALID, P709QualificationCandidate.MODEL)); repair.finish(null);
            }
            assertThatThrownBy(() -> capture.startAttempt(CASE, providerRequest(true))).isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void sdkResponseIsCapturedBeforeConversionWithExactPartsAndThinkingUsage(@TempDir Path temp) throws Exception {
        try (var capture = P709QualificationEvidence.create(temp.resolve("run"), identity(), Set.of(CASE))) {
            capture.startCase(CASE);
            try (var attempt = capture.startAttempt(CASE, providerRequest(false))) {
                P709QualificationEvidence.captureProviderResponse(com.google.genai.types.GenerateContentResponse.builder()
                        .modelVersion(P709QualificationCandidate.MODEL).responseId("sdk-response")
                        .candidates(List.of(com.google.genai.types.Candidate.builder().content(com.google.genai.types.Content.builder()
                                .parts(List.of(com.google.genai.types.Part.fromText(VALID))).build()).build()))
                        .usageMetadata(com.google.genai.types.GenerateContentResponseUsageMetadata.builder()
                                .promptTokenCount(10).candidatesTokenCount(20).totalTokenCount(33).thoughtsTokenCount(3).build()).build());
                attempt.finish(null);
            }
            var response = capture.snapshot().events().stream().filter(e -> e.kind().equals("RESPONSE")).findFirst().orElseThrow().data();
            assertThat(response.path("responseId").asText()).isEqualTo("sdk-response");
            assertThat(response.path("outputs").get(0).path("textParts").get(0).path("text").asText()).isEqualTo(VALID);
            assertThat(response.path("usage").path("thinkingTokens").asInt()).isEqualTo(3);
        }
    }

    @Test
    void persistenceFailureStopsBeforeProviderCallAndArtifactDigestRejectsTampering(@TempDir Path temp) throws Exception {
        ChatModel model = mock(ChatModel.class);
        var identity = identity();
        Path folder = temp.resolve("run");
        try (var capture = P709QualificationEvidence.create(folder, identity, Set.of(CASE))) {
            // Block the next checkpoint without changing any file permissions.
            Files.writeString(folder.resolve("000002.pending"), "simulated incomplete write");
            assertThatThrownBy(() -> collect(capture, model, CASE, identity)).isInstanceOf(IllegalStateException.class);
            verifyNoInteractions(model);
            assertThat(capture.snapshot().state()).isEqualTo("INTERRUPTED");
        }
        byte[] bytes = "synthetic report".getBytes(java.nio.charset.StandardCharsets.UTF_8);
        String digest = P709QualificationEvidence.sha256(bytes);
        P709QualificationEvidence.verifyArtifactDigest(bytes, digest);
        assertThatThrownBy(() -> P709QualificationEvidence.verifyArtifactDigest("altered".getBytes(), digest))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> P709QualificationEvidence.verifyArtifactDigest(bytes, null)).isInstanceOf(IllegalArgumentException.class);
        Path artifact = temp.resolve("artifact.json");
        P709QualificationEvidence.writeArtifact(artifact, bytes);
        assertThatThrownBy(() -> P709QualificationEvidence.writeArtifact(artifact, bytes)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void writesFreshOfflineCandidateIdentityAndHashesCaptureDependencies() throws Exception {
        var identity = identity();
        assertThat(identity.inputs()).containsEntry("model", P709QualificationCandidate.MODEL)
                .containsEntry("generation.initial.temperature", "omitted/provider-default")
                .containsEntry("generation.repair.topP", "omitted/provider-default")
                .containsKey("src/test/java/com/hippocampus/ai/evaluation/P709QualificationEvidence.java")
                .containsKey("src/test/java/com/hippocampus/ai/evaluation/P709QualificationCandidate.java");
        assertThat(identity.fingerprint()).isNotEqualTo("5ce08d5494c9c30b782381c2abfc41d803bfb80df6a5c7251aafd3792468daab");
        Path output = Path.of("target/p709-offline-identity.json");
        Files.createDirectories(output.getParent());
        Files.write(output, JSON.writerWithDefaultPrettyPrinter().writeValueAsBytes(identity));
        System.out.println("P7-09 offline candidate fingerprint: " + identity.fingerprint());
    }

    @Test
    void unrelatedV5ReportsKeepLatestAndEveryRepeatedRunCopy(@TempDir Path temp) throws Exception {
        Path latest = temp.resolve("gemini.json");
        Files.writeString(latest, "earlier report");
        GoldenAiLiveEvaluationRunner.publishCollectedReport(latest, "first".getBytes(), "v5", false);
        GoldenAiLiveEvaluationRunner.publishCollectedReport(latest, "second".getBytes(), "v5", false);
        assertThat(Files.readString(latest)).isEqualTo("second");
        try (var files = Files.list(temp)) {
            assertThat(files.filter(path -> !path.equals(latest)).map(path -> {
                try { return Files.readString(path); } catch (java.io.IOException failure) { throw new IllegalStateException(failure); }
            }).toList()).containsExactlyInAnyOrder("first", "second");
        }
    }

    @Test
    void offlineExportRecoversCompleteAndInterruptedCheckpointsWithoutRecollection(@TempDir Path temp) throws Exception {
        var identity = identity();
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(response(VALID, P709QualificationCandidate.MODEL));
        for (boolean finished : List.of(false, true)) {
            Path folder = temp.resolve(UUID.randomUUID().toString());
            String head;
            try (var capture = P709QualificationEvidence.create(folder, identity, Set.of(CASE))) {
                collect(capture, model, CASE, identity);
                if (finished) capture.finishRun();
                head = capture.head();
            }
            Files.writeString(folder.resolve("failed-report.json.pending"), "incomplete final export");
            var recovered = GoldenAiLiveEvaluationRunner.recoverCheckpointReport(folder, identity, Set.of(CASE), head);
            assertThat(recovered.cases()).hasSize(1);
            assertThat(recovered.evidenceCollectionStatus()).isEqualTo(finished ? PASS : FAIL);
            assertThat(recovered.qualificationStatus()).isEqualTo(finished ? PENDING : FAIL);
            assertThat(recovered.capture().state()).isEqualTo(finished ? "COMPLETE" : "INTERRUPTED");
        }
        verify(model, times(2)).call(any(Prompt.class));
    }

    @Test
    void persistedCheckpointTamperingAndChangedManifestCannotResume(@TempDir Path temp) throws Exception {
        var identity = identity();
        Path folder = temp.resolve("run");
        String head;
        ChatModel model = mock(ChatModel.class);
        when(model.call(any(Prompt.class))).thenReturn(response(VALID, P709QualificationCandidate.MODEL));
        try (var capture = P709QualificationEvidence.create(folder, identity, Set.of(CASE))) {
            collect(capture, model, CASE, identity);
            head = capture.head();
        }
        assertThatThrownBy(() -> P709QualificationEvidence.resume(folder,
                GoldenAiQualification.identity(Map.of("model", "different")), Set.of(CASE), head))
                .isInstanceOf(IllegalArgumentException.class);
        Path responseFile = folder.resolve("000003.json");
        var response = (tools.jackson.databind.node.ObjectNode) JSON.readTree(Files.readString(responseFile));
        ((tools.jackson.databind.node.ObjectNode) response.path("data")).put("returnedModel", "altered-model");
        Files.write(responseFile, JSON.writeValueAsBytes(response));
        assertThatThrownBy(() -> P709QualificationEvidence.resume(folder, identity, Set.of(CASE), head))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Corrupt");
        verify(model, times(1)).call(any(Prompt.class));
    }

    private static GoldenAiQualification.Identity identity() throws Exception {
        return GoldenAiQualification.currentIdentity("GEMINI", P709QualificationCandidate.MODEL);
    }
    private static ChatResponse response(String text, String model) {
        return new ChatResponse(List.of(new Generation(new AssistantMessage(text))), ChatResponseMetadata.builder()
                .model(model).id("synthetic-response").usage(new DefaultUsage(10, 20, 30)).build());
    }
    private static ProviderExecutionRequest providerRequest(boolean repair) {
        return new ProviderExecutionRequest(repair ? AiTaskType.STRUCTURED_OUTPUT_REPAIR : AiTaskType.RESPONSE_EVALUATION,
                AiOutputContract.RESPONSE_EVALUATION,
                new PromptContext(PromptId.HIPPOCAMPUS_SYSTEM_V1, repair ? PromptId.STRUCTURED_OUTPUT_REPAIR_V1 : PromptId.RESPONSE_EVALUATION_V9,
                        "Synthetic system", "Synthetic task", 0, 2048, List.of()), new ProviderRoute.Target(ProviderId.GEMINI, P709QualificationCandidate.MODEL));
    }
    private static GoldenAiLiveEvaluationRunner.ReportEntry collect(P709QualificationEvidence capture, ChatModel model,
            String caseId, GoldenAiQualification.Identity identity) {
        capture.startCase(caseId);
        var request = GoldenAiLiveEvaluationRunner.request(AiTaskType.RESPONSE_EVALUATION,
                new ResponseEvaluationInput("Why AV delay?", List.of("Allows ventricular filling"), "It allows ventricular filling",
                        "The delay allows ventricular filling"),
                new GoldenAiDataset.Learner("RETRIEVE", "CURRENT_ACTIVITY", "MAINTAIN", Map.of(), List.of()),
                List.of(), GroundingMode.GENERAL_KNOWLEDGE, AiOutputContract.RESPONSE_EVALUATION, PromptId.RESPONSE_EVALUATION_V9);
        var entry = new GoldenAiLiveEvaluationRunner().execute(new GoldenAiLiveEvaluationRunner.LiveProvider(ProviderId.GEMINI,
                        P709QualificationCandidate.MODEL, new GeminiProviderAdapter(P709QualificationCandidate.recordingModel(model)), "fixture"),
                caseId, "Synthetic evidence", request, new GoldenAiLiveEvaluationRunner.RequestPacer(0, ignored -> {}),
                ignored -> new GoldenAiSemanticEvaluator.Result(true, List.of()), capture);
        entry = GoldenAiLiveEvaluationRunner.withReview(entry, identity, new GoldenAiQualification.ReviewFile(List.of(), null));
        capture.finishCase(entry);
        return entry;
    }
    private static GoldenAiLiveEvaluationRunner.EvaluationReport report(P709QualificationEvidence capture,
            List<GoldenAiLiveEvaluationRunner.ReportEntry> entries) {
        return new GoldenAiLiveEvaluationRunner.EvaluationReport(capture.runId(), "v7", "GEMINI", P709QualificationCandidate.MODEL,
                PASS, PENDING, capture.snapshot().identity(), null, entries, capture.snapshot());
    }
}
