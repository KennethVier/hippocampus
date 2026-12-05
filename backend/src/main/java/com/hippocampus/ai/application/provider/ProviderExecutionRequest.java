package com.hippocampus.ai.application.provider;

import java.util.Objects;
import java.util.Optional;

import com.hippocampus.ai.application.prompt.PromptContext;
import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.routing.MultimodalContract;
import com.hippocampus.ai.application.routing.ProviderRoute;
import com.hippocampus.ai.domain.AiOutputContract;
import com.hippocampus.ai.domain.AiTaskType;
import com.hippocampus.rag.application.LoadEvidenceImage.Image;

public record ProviderExecutionRequest(
        AiTaskType taskType,
        AiOutputContract outputContract,
        PromptContext promptContext,
        ProviderRoute.Target target,
        Optional<Image> sourceImage) {

    public ProviderExecutionRequest(AiTaskType taskType, AiOutputContract outputContract,
            PromptContext promptContext, ProviderRoute.Target target) {
        this(taskType, outputContract, promptContext, target, Optional.empty());
    }

    public ProviderExecutionRequest {
        Objects.requireNonNull(taskType, "taskType must not be null");
        Objects.requireNonNull(outputContract, "outputContract must not be null");
        Objects.requireNonNull(promptContext, "promptContext must not be null");
        Objects.requireNonNull(target, "target must not be null");
        Objects.requireNonNull(sourceImage, "sourceImage must not be null");
        if (target.multimodalContract().isPresent() != sourceImage.isPresent()
                || (promptContext.systemPromptId() == PromptId.HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1)
                        != sourceImage.isPresent()) {
            throw new IllegalArgumentException("Provider route, prompt and source image must agree");
        }
        sourceImage.ifPresent(image -> {
            MultimodalContract contract = new MultimodalContract(taskType, image.scope().groundingMode(),
                    outputContract, promptContext.systemPromptId(), promptContext.taskPromptId(), image.format());
            if (!target.multimodalContract().orElseThrow().equals(contract)) {
                throw new IllegalArgumentException("Provider route does not match the source-image contract");
            }
            if (promptContext.includedSources().stream().anyMatch(source ->
                    !image.scope().allows(source.materialVersionId(), source.documentNodeId()))
                    || promptContext.includedSources().stream().noneMatch(source ->
                            image.linkedChunkIds().contains(source.chunkId())
                                    && image.source().materialId().equals(source.materialId())
                                    && image.source().materialVersionId().equals(source.materialVersionId()))) {
                throw new IllegalArgumentException("Source image must be linked to authorized prompt evidence");
            }
        });
    }

    public ProviderExecutionRequest withTarget(ProviderRoute.Target alternate) {
        return new ProviderExecutionRequest(taskType, outputContract, promptContext, alternate, sourceImage);
    }
}
