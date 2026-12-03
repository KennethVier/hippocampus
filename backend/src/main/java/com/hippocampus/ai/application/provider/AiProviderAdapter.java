package com.hippocampus.ai.application.provider;

import com.hippocampus.ai.application.routing.ProviderId;
import com.hippocampus.ai.domain.AiTaskType;

public interface AiProviderAdapter {
    ProviderId providerId();

    boolean supports(AiTaskType taskType);

    /** Transport support for complete structured requests with a source image. */
    default boolean supportsSourceImages() {
        return false;
    }

    ProviderExecutionResult execute(ProviderExecutionRequest request);

    ProviderEventStream stream(ProviderExecutionRequest request);
}
