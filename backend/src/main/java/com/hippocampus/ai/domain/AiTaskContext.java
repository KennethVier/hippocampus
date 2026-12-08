package com.hippocampus.ai.domain;

public sealed interface AiTaskContext permits
        ExplanationInput,
        VisualIdentificationInput,
        QuestionGenerationInput,
        ResponseEvaluationInput,
        ConceptConnectionInput,
        ContextualApplicationInput,
        StructuredOutputRepairInput {}
