package com.hippocampus.ai.application.prompt;

public record PromptTokenBudget(int maxContextTokens, int reservedOutputTokens) {

    public static final PromptTokenBudget VISUAL_IDENTIFICATION_V2 = new PromptTokenBudget(9728, 3072);

    public static final int V9_RESPONSE_EVALUATION_OUTPUT_TOKENS = 4_096;

    public PromptTokenBudget {
        if (reservedOutputTokens <= 0) {
            throw new IllegalArgumentException("reservedOutputTokens must be positive");
        }
        if (maxContextTokens <= reservedOutputTokens) {
            throw new IllegalArgumentException(
                    "maxContextTokens must be greater than reservedOutputTokens");
        }
    }

    public int maxInputTokens() {
        return maxContextTokens - reservedOutputTokens;
    }
}
