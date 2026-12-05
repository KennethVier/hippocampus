package com.hippocampus.ai.application.routing;

import java.util.Objects;

import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.domain.AiOutputContract;
import com.hippocampus.ai.domain.AiTaskType;
import com.hippocampus.rag.application.LoadEvidenceImage.Format;
import com.hippocampus.rag.domain.GroundingMode;

/** The source-image request shape qualified by evaluation for a specific model. */
public record MultimodalContract(
        AiTaskType taskType,
        GroundingMode groundingMode,
        AiOutputContract outputContract,
        PromptId systemPromptId,
        PromptId taskPromptId,
        Format imageFormat) {

    public MultimodalContract {
        Objects.requireNonNull(taskType);
        Objects.requireNonNull(groundingMode);
        Objects.requireNonNull(outputContract);
        Objects.requireNonNull(taskPromptId);
        Objects.requireNonNull(imageFormat);
        if (taskType == AiTaskType.RESPONSE_EVALUATION || taskType == AiTaskType.STRUCTURED_OUTPUT_REPAIR
                || groundingMode == GroundingMode.GENERAL_KNOWLEDGE
                || systemPromptId != PromptId.HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1
                || !taskPromptId.supports(taskType) || !outputContract.name().equals(taskType.name())) {
            throw new IllegalArgumentException("Unsupported source-image contract");
        }
    }
}
