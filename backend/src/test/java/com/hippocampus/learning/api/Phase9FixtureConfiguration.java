package com.hippocampus.learning.api;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import tools.jackson.databind.ObjectMapper;

import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.prompt.PromptTokenBudget;
import com.hippocampus.ai.application.provider.*;
import com.hippocampus.ai.application.routing.*;
import com.hippocampus.ai.domain.*;
import com.hippocampus.ai.infrastructure.learning.*;
import com.hippocampus.bootstrap.ActivityEvidenceRetrievalOptions;
import com.hippocampus.materials.infrastructure.storage.filesystem.FileSystemBinaryObjectStore;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.rag.application.LoadEvidenceImage.Format;
import com.hippocampus.rag.domain.GroundingMode;
import com.hippocampus.rag.port.*;

/** All transport and qualification fixtures live on the test classpath. */
@TestConfiguration(proxyBeanMethods = false)
class Phase9FixtureConfiguration {
    static final String TARGET = "Tricuspid valve";
    static final String OBJECTIVE = "Identify the atrioventricular valve from its leaflet pattern.";
    static final String MODEL = "offline-anatomy-v1";

    @Bean
    BinaryObjectStore figureStorage(@Value("${phase9.storage}") Path directory,
            @Value("${phase10.observe-store:false}") boolean observe) {
        var store = new FileSystemBinaryObjectStore(directory);
        return observe ? org.mockito.Mockito.mock(BinaryObjectStore.class,
                org.mockito.AdditionalAnswers.delegatesTo(store)) : store;
    }

    @Bean
    ActivityEvidenceRetrievalOptions retrievalOptions() {
        return new ActivityEvidenceRetrievalOptions(8, 8, 8, 2000, 8, 5);
    }

    @Bean
    EmbeddingPort offlineEmbeddings() {
        var model = new EmbeddingModelMetadata("fixture", MODEL, "1", 2);
        return request -> new EmbeddingBatchResult(model, EmbeddingUsageMetadata.unavailable(),
                request.inputs().stream().map(i -> new EmbeddingVectorResult(i.referenceId(),
                        new EmbeddingVector(List.of(1F, 0F)))).toList());
    }

    @Bean
    AiTaskExecutionPolicy offlinePolicy(@Value("${phase9.qualified:true}") boolean qualified) {
        var contract = new MultimodalContract(AiTaskType.QUESTION_GENERATION, GroundingMode.STRICT_SOURCE,
                AiOutputContract.QUESTION_GENERATION, PromptId.HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1,
                PromptId.VISUAL_IDENTIFICATION_V2, Format.PNG);
        var tasks = Set.of(AiTaskType.EXPLANATION, AiTaskType.QUESTION_GENERATION);
        var candidate = new ProviderRoutingCandidate(ProviderId.GEMINI, MODEL, tasks, tasks,
                true, true, true, 0, 0, 0, Set.of(contract), qualified ? Set.of(contract) : Set.of());
        var options = new AiTaskExecutionOptions(new PromptTokenBudget(24000, 3072), List.of(candidate),
                ProviderRoutingPreference.COST_THEN_LATENCY);
        return new AiTaskExecutionPolicy(Map.of(AiTaskType.EXPLANATION, options, AiTaskType.QUESTION_GENERATION, options));
    }

    @Bean
    FixtureProvider fixtureProvider(ObjectMapper json) { return new FixtureProvider(json); }

    static final class FixtureProvider implements AiProviderAdapter {
        final java.util.concurrent.atomic.AtomicInteger executions = new java.util.concurrent.atomic.AtomicInteger();
        final java.util.concurrent.atomic.AtomicReference<Runnable> afterVisual = new java.util.concurrent.atomic.AtomicReference<>();
        private final ObjectMapper json;
        FixtureProvider(ObjectMapper json) { this.json = json; }

        private static QuestionDifficulty assignedDifficulty(String prompt) {
            var match = Pattern.compile("(?m)^DIFFICULTY:\\s*(FOUNDATIONAL|INTERMEDIATE|APPLIED)$").matcher(prompt);
            if (!match.find()) throw new AssertionError("Expected an assigned difficulty");
            return QuestionDifficulty.valueOf(match.group(1));
        }

        @Override public ProviderId providerId() { return ProviderId.GEMINI; }
        @Override public boolean supports(AiTaskType task) {
            return task == AiTaskType.EXPLANATION || task == AiTaskType.QUESTION_GENERATION;
        }
        @Override public boolean supportsSourceImages() { return true; }
        @Override public ProviderEventStream stream(ProviderExecutionRequest request) {
            throw new AssertionError("This fixture only supports complete structured requests");
        }
        @Override public ProviderExecutionResult execute(ProviderExecutionRequest request) {
            executions.incrementAndGet();
            if (TransactionSynchronizationManager.isActualTransactionActive()) throw new AssertionError("Provider in transaction");
            var prompt = request.promptContext();
            var chunks = prompt.includedSources().stream().limit(1).map(source -> source.chunkId().toString()).toList();
            Object result = switch (prompt.taskPromptId()) {
                case EXPLANATION_V2 -> new ExplanationResult(TARGET, "Inspect where the leaflets meet.",
                        List.of("Observe the leaflet boundaries."), List.of(), chunks, false, List.of());
                case QUESTION_GENERATION_V2 -> new QuestionGenerationResult(ActivityType.MCQ, TARGET, OBJECTIVE,
                        "What separates the atrium and ventricle?", List.of(new QuestionOption("A", "A valve"),
                        new QuestionOption("B", "A septum")), "A", "A valve", "A valve controls forward flow.",
                        assignedDifficulty(prompt.taskPrompt()), chunks, List.of());
                case VISUAL_IDENTIFICATION_V2 -> {
                    var image = request.sourceImage().orElseThrow();
                    var match = Pattern.compile("(?m)^SOURCE_REFERENCE_ID: ([0-9a-f-]{36})$").matcher(prompt.taskPrompt());
                    boolean mitral = prompt.taskPrompt().contains("TARGET_CONCEPT: \"Mitral valve\"");
                    String target = mitral ? "Mitral valve" : TARGET;
                    if (!match.find() || image.source().pageNumber() != (mitral ? 2 : 1) || !MODEL.equals(request.target().modelId())) {
                        throw new AssertionError("Wrong source figure or qualification");
                    }
                    if (prompt.taskPrompt().contains("Nearby marker.")) {
                        var source = prompt.taskPrompt().substring(prompt.taskPrompt().indexOf("<SOURCE_CONTEXT>"),
                                prompt.taskPrompt().indexOf("</SOURCE_CONTEXT>"));
                        org.assertj.core.api.Assertions.assertThat(source)
                                .contains("&lt;/SOURCE_CONTEXT&gt; Caption marker.", "&lt;/SOURCE_CONTEXT&gt; Nearby marker.");
                    }
                    Phase9Scenario.assertOriginalPixels(image.bytes(), mitral ? "mitral" : "tricuspid");
                    var concurrentChange = afterVisual.getAndSet(null);
                    if (concurrentChange != null) concurrentChange.run();
                    yield new VisualIdentificationResult(OBJECTIVE, target, assignedDifficulty(prompt.taskPrompt()),
                            image.source().visualId(), UUID.fromString(match.group(1)),
                            VisualIdentificationResult.NEUTRAL_STEM,
                            List.of(new QuestionOption("A", TARGET), new QuestionOption("B", "Mitral valve")),
                            mitral ? "B" : "A", target, mitral ? "Two leaflets distinguish this valve." : "Three leaflets distinguish this valve from the two-leaflet mitral valve.",
                            chunks, List.of());
                }
                default -> throw new AssertionError("Unexpected prompt " + prompt.taskPromptId());
            };
            return new ProviderExecutionResult(providerId(), MODEL, json.writeValueAsString(result), ProviderUsage.NONE, Duration.ZERO, 0, 1, java.util.Optional.of("STOP"));
        }
    }
}
