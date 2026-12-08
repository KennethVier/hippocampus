package com.hippocampus.ai.domain;

import java.util.Objects;
import java.util.UUID;

public record VisualIdentificationInput(String learningObjective, String targetConcept,
        QuestionDifficulty difficulty, UUID visualId, UUID sourceReferenceId) implements AiTaskContext {
    public VisualIdentificationInput {
        learningObjective = ContractChecks.requiredText(learningObjective, "learningObjective");
        targetConcept = ContractChecks.requiredText(targetConcept, "targetConcept");
        if (learningObjective.length() > 2000 || targetConcept.length() > 500) {
            throw new IllegalArgumentException("Visual identification target exceeds contract bounds");
        }
        Objects.requireNonNull(difficulty);
        Objects.requireNonNull(visualId);
        Objects.requireNonNull(sourceReferenceId);
    }
}
