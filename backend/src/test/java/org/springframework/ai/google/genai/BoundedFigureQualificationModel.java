package org.springframework.ai.google.genai;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentResponse;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.ai.model.tool.ToolCallingManager;
import org.springframework.core.retry.RetryPolicy;
import org.springframework.core.retry.RetryTemplate;

/** Observe the provider's own modelVersion before the adapter can substitute a requested identity. */
public final class BoundedFigureQualificationModel extends GoogleGenAiChatModel {
    private final String expected;
    private final int limit;
    private int attempts;
    private String returnedModel;

    public BoundedFigureQualificationModel(Client client, String model, int limit) {
        super(client, GoogleGenAiChatOptions.builder().model(model).build(),
                ToolCallingManager.builder().observationRegistry(ObservationRegistry.NOOP).build(),
                new RetryTemplate(RetryPolicy.withMaxRetries(0)), ObservationRegistry.NOOP);
        this.expected = model;
        this.limit = limit;
    }

    @Override
    GenerateContentResponse getContentResponse(GeminiRequest request) {
        if (!expected.equals(request.modelName()) || attempts >= limit) throw new IllegalStateException("Outside approved budget");
        attempts++;
        returnedModel = null;
        var result = super.getContentResponse(request);
        returnedModel = result.modelVersion().orElse("");
        return result;
    }

    public String returnedModel() { return returnedModel; }
}
