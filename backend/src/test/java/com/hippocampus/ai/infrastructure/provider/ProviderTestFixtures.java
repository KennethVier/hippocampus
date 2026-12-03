package com.hippocampus.ai.infrastructure.provider;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hippocampus.ai.application.prompt.PromptContext;
import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.provider.ProviderExecutionRequest;
import com.hippocampus.ai.application.provider.ProviderExecutionResult;
import com.hippocampus.ai.application.routing.MultimodalContract;
import com.hippocampus.ai.application.routing.ProviderId;
import com.hippocampus.ai.application.routing.ProviderRoute;
import com.hippocampus.ai.application.routing.ProviderRouter;
import com.hippocampus.ai.application.routing.ProviderRoutingCandidate;
import com.hippocampus.ai.application.routing.ProviderRoutingPreference;
import com.hippocampus.ai.application.validation.AiOutputValidator;
import com.hippocampus.ai.application.validation.AiSchemaValidationException;
import com.hippocampus.ai.domain.AiOutputContract;
import com.hippocampus.ai.domain.AiTaskType;
import com.hippocampus.ai.domain.ValidatedAiResult;
import com.hippocampus.ai.infrastructure.validation.JacksonAiStructuredOutputDecoder;
import com.hippocampus.rag.application.LoadEvidenceImage.Image;
import com.hippocampus.testing.EvidenceImageFixture;

public final class ProviderTestFixtures {
    private ProviderTestFixtures() {}

    public static ProviderExecutionRequest request(ProviderId providerId, String modelId) {
        return new ProviderExecutionRequest(
                AiTaskType.EXPLANATION,
                AiOutputContract.EXPLANATION,
                new PromptContext(
                        PromptId.HIPPOCAMPUS_SYSTEM_V1,
                        PromptId.EXPLANATION_V1,
                        "system-policy-secret-marker",
                        "student-task-secret-marker",
                        10,
                        64,
                        List.of()),
                new ProviderRoute.Target(providerId, modelId));
    }

    public static ProviderExecutionRequest liveExplanationRequest(ProviderId providerId, String modelId) {
        return new ProviderExecutionRequest(
                AiTaskType.EXPLANATION,
                AiOutputContract.EXPLANATION,
                new PromptContext(
                        PromptId.HIPPOCAMPUS_SYSTEM_V1,
                        PromptId.EXPLANATION_V1,
                        "You are the educational AI component of Hippocampus. Return only valid JSON matching the requested schema.",
                        """
                                Explain in one sentence why the atrioventricular node delays cardiac conduction.
                                Return only this JSON object shape with every field present:
                                {
                                  "concept": "string",
                                  "explanation": "string",
                                  "keyPoints": ["string"],
                                  "prerequisitesUsed": ["string"],
                                  "sourceReferences": [],
                                  "supplementalKnowledgeUsed": true,
                                  "limitations": []
                                }
                                """,
                        100,
                        1024,
                        List.of()),
                new ProviderRoute.Target(providerId, modelId));
    }

    public static ProviderExecutionRequest imageRequest(ProviderId providerId, String modelId) {
        Image image = EvidenceImageFixture.load(new UUID(0, 10));
        PromptContext prompt = new PromptContext(PromptId.HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1,
                PromptId.EXPLANATION_V1, "bounded system policy", "bounded task context", 10, 64,
                List.of(new PromptContext.IncludedSource(1, EvidenceImageFixture.CHUNK,
                        EvidenceImageFixture.MATERIAL, EvidenceImageFixture.VERSION, EvidenceImageFixture.NODE, 1, 1)));
        MultimodalContract contract = new MultimodalContract(AiTaskType.EXPLANATION, image.scope().groundingMode(),
                AiOutputContract.EXPLANATION, prompt.systemPromptId(), prompt.taskPromptId(), image.format());
        ProviderRoutingCandidate candidate = new ProviderRoutingCandidate(providerId, modelId,
                Set.of(contract.taskType()), Set.of(contract.taskType()), true, true, true, 0, 0, 0,
                Set.of(contract), Set.of(contract));
        ProviderRoute.Target target = new ProviderRouter().routeMultimodal(contract, List.of(candidate),
                ProviderRoutingPreference.COST_THEN_LATENCY).primary();
        return new ProviderExecutionRequest(contract.taskType(), contract.outputContract(), prompt, target,
                Optional.of(image));
    }

    public static ValidatedAiResult<?> validateLiveExplanation(ProviderExecutionResult result) {
        try {
            return new AiOutputValidator(new JacksonAiStructuredOutputDecoder())
                    .validate(result, AiOutputContract.EXPLANATION);
        } catch (AiSchemaValidationException failure) {
            String trimmedOutput = result.rawContent().strip();
            throw new AssertionError("""
                    provider: %s
                    model: %s
                    output contract: %s
                    schema failure reason: %s
                    output token count: %s
                    raw response character count: %d
                    trimmed output starts with "{": %s
                    trimmed output ends with "}": %s
                    raw output contains a Markdown code fence ("```"): %s
                    """.formatted(
                            result.providerId(),
                            result.modelId(),
                            failure.outputContract(),
                            failure.reason(),
                            result.usage().outputTokens().map(String::valueOf).orElse("unknown"),
                            result.rawContent().length(),
                            trimmedOutput.startsWith("{"),
                            trimmedOutput.endsWith("}"),
                            result.rawContent().contains("```")).strip());
        }
    }
}
