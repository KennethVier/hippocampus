package com.hippocampus.ai.application.prompt;

import com.hippocampus.ai.domain.AiTaskType;
import java.util.Optional;

public enum PromptId {
    HIPPOCAMPUS_SYSTEM_V1(1, null),
    HIPPOCAMPUS_MULTIMODAL_SYSTEM_V1(1, null),
    EXPLANATION_V1(1, AiTaskType.EXPLANATION),
    EXPLANATION_V2(2, AiTaskType.EXPLANATION),
    QUESTION_GENERATION_V1(1, AiTaskType.QUESTION_GENERATION),
    QUESTION_GENERATION_V2(2, AiTaskType.QUESTION_GENERATION),
    VISUAL_IDENTIFICATION_V1(1, AiTaskType.QUESTION_GENERATION),
    VISUAL_IDENTIFICATION_V2(2, AiTaskType.QUESTION_GENERATION),
    RESPONSE_EVALUATION_V1(1, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V2(2, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V3(3, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V4(4, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V5(5, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V6(6, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V7(7, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V8(8, AiTaskType.RESPONSE_EVALUATION),
    RESPONSE_EVALUATION_V9(9, AiTaskType.RESPONSE_EVALUATION),
    CONCEPT_CONNECTION_V1(1, AiTaskType.CONCEPT_CONNECTION),
    CONCEPT_CONNECTION_V2(2, AiTaskType.CONCEPT_CONNECTION),
    CONTEXTUAL_APPLICATION_V1(1, AiTaskType.CONTEXTUAL_APPLICATION),
    STRUCTURED_OUTPUT_REPAIR_V1(1, AiTaskType.STRUCTURED_OUTPUT_REPAIR);

    private final int version;
    private final AiTaskType taskType;

    PromptId(int version, AiTaskType taskType) {
        this.version = version;
        this.taskType = taskType;
    }

    public int version() {
        return version;
    }

    public Optional<AiTaskType> taskType() {
        return Optional.ofNullable(taskType);
    }

    public boolean isSystemPolicy() {
        return taskType == null;
    }

    public boolean supports(AiTaskType candidate) {
        return taskType == candidate;
    }
}
