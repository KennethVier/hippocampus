package com.hippocampus.ai.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;
import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.hippocampus.ai.application.AiExecutionOrchestrator;
import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.prompt.PromptContextBuilder;
import com.hippocampus.ai.application.prompt.PromptTemplateRegistry;
import com.hippocampus.ai.application.prompt.PromptTokenBudget;
import com.hippocampus.ai.application.request.AiRequestPriority;
import com.hippocampus.ai.application.routing.ProviderRoutingPreference;
import com.hippocampus.ai.domain.*;
import com.hippocampus.ai.infrastructure.learning.*;
import com.hippocampus.learning.port.ResponseEvaluationPort;
import com.hippocampus.rag.domain.GroundingMode;

class GoldenAiProductionContextTests {
    @Test
    void everyV7CaseMatchesProductionRequestAndRenderedContextWithoutProviderIo() {
        var orchestrator = mock(AiExecutionOrchestrator.class);
        var policy = mock(AiTaskExecutionPolicy.class);
        var budget = new PromptTokenBudget(131_072, 2048);
        var candidates = List.of(new com.hippocampus.ai.application.routing.ProviderRoutingCandidate(
                com.hippocampus.ai.application.routing.ProviderId.GEMINI, "fixture",
                java.util.Set.of(AiTaskType.RESPONSE_EVALUATION), java.util.Set.of(AiTaskType.RESPONSE_EVALUATION),
                true, true, true, 0, 0, 0));
        when(policy.optionsFor(AiTaskType.RESPONSE_EVALUATION)).thenReturn(
                new AiTaskExecutionOptions(budget, candidates, ProviderRoutingPreference.LATENCY_THEN_COST));
        when(orchestrator.execute(any(), any(), any(), anyList(), any())).thenReturn(
                CompletableFuture.completedFuture(new ValidatedAiResult<>(
                        new ResponseEvaluationResult(Evaluation.INCORRECT, List.of(), List.of("Gap"), List.of(),
                                "Fixture feedback", EvaluationCertainty.SUFFICIENT, RecommendedAction.RETRY,
                                List.of(), List.of()),
                        new ValidatedAiResult.ExecutionMetadata("GEMINI", "fixture", "fixture",
                                PromptId.RESPONSE_EVALUATION_V9.name(), "9"))));
        // Isolated constructor seam only; no environment/release configuration is changed.
        var production = new AiResponseEvaluationAdapter(orchestrator, policy, PromptId.RESPONSE_EVALUATION_V9.name());
        var builder = new PromptContextBuilder(new PromptTemplateRegistry(), String::length);
        var cases = new GoldenAiDatasetLoader().loadAll("v7").responseEvaluations();
        assertThat(cases).hasSize(9);
        for (var golden : cases) {
            clearInvocations(orchestrator);
            production.evaluate(new ResponseEvaluationPort.Request(golden.question(), golden.expectedConcepts(),
                    golden.expectedAnswer(), golden.studentResponse()));
            var captor = ArgumentCaptor.forClass(AiTaskRequest.class);
            verify(orchestrator).execute(captor.capture(), eq(AiRequestPriority.INTERACTIVE_EVALUATION),
                    eq(GoldenAiLiveEvaluationRunner.V9_PROMPT_BUDGET),
                    eq(candidates), eq(ProviderRoutingPreference.LATENCY_THEN_COST));
            var qualified = GoldenAiLiveEvaluationRunner.request(AiTaskType.RESPONSE_EVALUATION,
                    new ResponseEvaluationInput(golden.question(), golden.expectedConcepts(),
                            golden.expectedAnswer(), golden.studentResponse()),
                    golden.learner(), golden.sourceEvidence(), golden.groundingMode(),
                    AiOutputContract.RESPONSE_EVALUATION, PromptId.RESPONSE_EVALUATION_V9);
            assertThat(qualified.groundingMode()).isEqualTo(GroundingMode.GENERAL_KNOWLEDGE);
            assertThat(qualified.evidencePackage().chunks()).isEmpty();
            assertThat(qualified).as(golden.caseId()).isEqualTo(captor.getValue());
            var v9Budget = GoldenAiLiveEvaluationRunner.V9_PROMPT_BUDGET;
            assertThat(builder.build(qualified, v9Budget)).isEqualTo(builder.build(captor.getValue(), v9Budget));
        }
    }
}
