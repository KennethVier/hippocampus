package org.springframework.ai.google.genai;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentResponse;
import com.hippocampus.ai.evaluation.P709QualificationEvidence;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

/** Qualification-only seam immediately before SDK transport and before Spring response conversion. */
public class P709GoogleGenAiChatModel extends GoogleGenAiChatModel {
    public P709GoogleGenAiChatModel(Client client, String model) {
        super(client, GoogleGenAiChatOptions.builder().model(model).build(),
                ToolCallingManager.builder().observationRegistry(ObservationRegistry.NOOP).build(),
                new RetryTemplate(RetryPolicy.withMaxRetries(0)), ObservationRegistry.NOOP);
    }

    public static GeminiRequest withoutDeprecatedSampling(GeminiRequest request) {
        return new GeminiRequest(request.contents(), request.modelName(), request.config().toBuilder()
                .clearTemperature().clearTopP().clearTopK().build());
    }

    @Override
    GenerateContentResponse getContentResponse(GeminiRequest request) {
        try {
            GenerateContentResponse response = super.getContentResponse(withoutDeprecatedSampling(request));
            P709QualificationEvidence.captureProviderResponse(response);
            return response;
        } catch (RuntimeException failure) {
            P709QualificationEvidence.captureProviderFailure(failure);
            throw failure;
        }
    }
}
