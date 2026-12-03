package com.hippocampus.ai.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;

import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.routing.MultimodalContract;
import com.hippocampus.ai.application.routing.ProviderId;
import com.hippocampus.ai.application.routing.ProviderRoutingPreference;
import com.hippocampus.ai.domain.AiTaskType;
import com.hippocampus.ai.domain.AiOutputContract;
import com.hippocampus.ai.infrastructure.learning.AiTaskExecutionOptions;
import com.hippocampus.ai.infrastructure.learning.AiTaskExecutionPolicy;
import com.hippocampus.rag.application.LoadEvidenceImage.Format;
import com.hippocampus.rag.domain.GroundingMode;

class AiTaskExecutionPropertiesTests {

    @Test
    void requiresContextualApplicationTaskConfiguration() {
        AiTaskExecutionProperties properties = propertiesForRequiredTasks();
        Map<AiTaskType, AiTaskExecutionProperties.TaskProperties> tasks =
                new EnumMap<>(properties.getTasks());
        tasks.remove(AiTaskType.CONTEXTUAL_APPLICATION);
        properties.setTasks(tasks);

        assertThatThrownBy(() -> properties.toPolicy(Set.of(ProviderId.GEMINI), Set.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("missing task configuration for CONTEXTUAL_APPLICATION");
    }

    @Test
    void mapsContextualApplicationTaskConfigurationIntoExecutionPolicy() {
        AiTaskExecutionPolicy policy = propertiesForRequiredTasks().toPolicy(Set.of(ProviderId.GEMINI), Set.of());

        AiTaskExecutionOptions options = policy.optionsFor(AiTaskType.CONTEXTUAL_APPLICATION);
        assertThat(options.tokenBudget().maxContextTokens()).isEqualTo(2_000);
        assertThat(options.tokenBudget().reservedOutputTokens()).isEqualTo(300);
        assertThat(options.routingPreference()).isEqualTo(ProviderRoutingPreference.COST_THEN_LATENCY);
        assertThat(options.routingCandidates()).singleElement().satisfies(candidate -> {
            assertThat(candidate.providerId()).isEqualTo(ProviderId.GEMINI);
            assertThat(candidate.modelId()).isEqualTo("configured-model");
            assertThat(candidate.evaluationApprovedTasks()).contains(AiTaskType.CONTEXTUAL_APPLICATION);
            assertThat(candidate.supportedMultimodalContracts()).isEmpty();
            assertThat(candidate.evaluationApprovedMultimodalContracts()).isEmpty();
        });
    }

    @Test
    void rejectsContextualApplicationWithoutEvaluationApprovedEligibleRoute() {
        AiTaskExecutionProperties properties = propertiesForRequiredTasks();
        AiTaskExecutionProperties.TaskProperties task = taskProperties(AiTaskType.CONTEXTUAL_APPLICATION);
        task.getCandidates().getFirst().setEvaluationApprovedTasks(Set.of());
        Map<AiTaskType, AiTaskExecutionProperties.TaskProperties> tasks =
                new EnumMap<>(properties.getTasks());
        tasks.put(AiTaskType.CONTEXTUAL_APPLICATION, task);
        properties.setTasks(tasks);

        assertThatThrownBy(() -> properties.toPolicy(Set.of(ProviderId.GEMINI), Set.of()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(
                        "no evaluation-approved eligible route is configured for CONTEXTUAL_APPLICATION");
    }

    @Test
    void bindsExplicitImageContractsAndRequiresTransportForAnApprovedRoute() {
        String entry = "candidate.supported-multimodal-contracts[0].";
        AiTaskExecutionProperties.CandidateProperties bound = new Binder(new MapConfigurationPropertySource(Map.of(
                entry + "task-type", "EXPLANATION",
                entry + "grounding-mode", "STRICT_SOURCE",
                entry + "output-contract", "EXPLANATION",
                entry + "system-prompt-id", "HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1",
                entry + "task-prompt-id", "EXPLANATION_V1",
                entry + "image-format", "PNG")))
                .bind("candidate", Bindable.of(AiTaskExecutionProperties.CandidateProperties.class)).get();
        MultimodalContract contract = new MultimodalContract(AiTaskType.EXPLANATION, GroundingMode.STRICT_SOURCE,
                AiOutputContract.EXPLANATION, PromptId.HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1,
                PromptId.EXPLANATION_V1, Format.PNG);
        assertThat(bound.getSupportedMultimodalContracts()).containsExactly(contract);
        assertThat(bound.getEvaluationApprovedMultimodalContracts()).isEmpty();

        AiTaskExecutionProperties properties = propertiesForRequiredTasks();
        AiTaskExecutionProperties.CandidateProperties candidate =
                properties.getTasks().get(AiTaskType.EXPLANATION).getCandidates().getFirst();
        candidate.setSupportedMultimodalContracts(bound.getSupportedMultimodalContracts());
        candidate.setEvaluationApprovedMultimodalContracts(Set.of(contract));

        assertThatThrownBy(() -> properties.toPolicy(Set.of(ProviderId.GEMINI), Set.of()))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("unavailable image transport");
        assertThat(properties.toPolicy(Set.of(ProviderId.GEMINI), Set.of(ProviderId.GEMINI))
                .optionsFor(AiTaskType.EXPLANATION).routingCandidates().getFirst()
                .evaluationApprovedMultimodalContracts()).containsExactly(contract);
    }

    private static AiTaskExecutionProperties propertiesForRequiredTasks() {
        AiTaskExecutionProperties properties = new AiTaskExecutionProperties();
        EnumMap<AiTaskType, AiTaskExecutionProperties.TaskProperties> tasks =
                new EnumMap<>(AiTaskType.class);
        for (AiTaskType taskType : List.of(
                AiTaskType.EXPLANATION,
                AiTaskType.QUESTION_GENERATION,
                AiTaskType.RESPONSE_EVALUATION,
                AiTaskType.CONCEPT_CONNECTION,
                AiTaskType.CONTEXTUAL_APPLICATION)) {
            tasks.put(taskType, taskProperties(taskType));
        }
        properties.setTasks(tasks);
        return properties;
    }

    private static AiTaskExecutionProperties.TaskProperties taskProperties(AiTaskType taskType) {
        AiTaskExecutionProperties.CandidateProperties candidate =
                new AiTaskExecutionProperties.CandidateProperties();
        candidate.setProviderId(ProviderId.GEMINI);
        candidate.setModelId("configured-model");
        candidate.setSupportedTasks(Set.of(taskType));
        candidate.setEvaluationApprovedTasks(Set.of(taskType));
        candidate.setAvailable(true);
        candidate.setQuotaAvailable(true);
        candidate.setRateLimitAvailable(true);
        candidate.setCostRank(0);
        candidate.setLatencyRank(0);
        candidate.setRoutingPriority(0);

        AiTaskExecutionProperties.TaskProperties task = new AiTaskExecutionProperties.TaskProperties();
        task.setMaxContextTokens(2_000);
        task.setReservedOutputTokens(300);
        task.setRoutingPreference(ProviderRoutingPreference.COST_THEN_LATENCY);
        task.setCandidates(List.of(candidate));
        return task;
    }
}
