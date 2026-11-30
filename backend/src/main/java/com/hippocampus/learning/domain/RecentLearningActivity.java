package com.hippocampus.learning.domain;

import java.util.Objects;
import java.util.UUID;

public record RecentLearningActivity(
        UUID learningActivityId,
        String conceptKey,
        String activityType,
        String questionIntent,
        LearningDifficulty difficulty,
        UUID sessionId,
        String templateSignature,
        RecordedAttemptOutcome attemptOutcome,
        LearningActivityIntent repetitionIntent,
        boolean validatedContent) {

    public RecentLearningActivity {
        Objects.requireNonNull(learningActivityId, "learningActivityId must not be null");
        conceptKey = requireNonBlank(conceptKey, "conceptKey");
        activityType = requireNonBlank(activityType, "activityType");
        if (questionIntent != null && questionIntent.isBlank()) {
            throw new IllegalArgumentException("questionIntent must not be blank");
        }
        Objects.requireNonNull(difficulty, "difficulty must not be null");
        Objects.requireNonNull(sessionId, "sessionId must not be null");
        if (templateSignature != null && templateSignature.isBlank()) {
            throw new IllegalArgumentException("templateSignature must not be blank");
        }
        Objects.requireNonNull(repetitionIntent, "repetitionIntent must not be null");
    }

    public RecentLearningActivity(
            UUID learningActivityId,
            String conceptKey,
            String activityType,
            String questionIntent,
            LearningDifficulty difficulty,
            UUID sessionId) {
        this(
                learningActivityId,
                conceptKey,
                activityType,
                questionIntent,
                difficulty,
                sessionId,
                null,
                null,
                LearningActivityIntent.STANDARD,
                false);
    }

    public boolean isUnsuccessfulAttempt() {
        return attemptOutcome == RecordedAttemptOutcome.LEGACY_PARTIAL || attemptOutcome == RecordedAttemptOutcome.INCORRECT;
    }

    private static String requireNonBlank(String value, String fieldName) {
        Objects.requireNonNull(value, fieldName + " must not be null");
        if (value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank");
        }
        return value;
    }
}
