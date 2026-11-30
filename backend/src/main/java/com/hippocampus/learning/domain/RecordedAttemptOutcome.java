package com.hippocampus.learning.domain;

/** Read-only historical meaning. New grades use AttemptOutcome exclusively. */
public enum RecordedAttemptOutcome {
    CORRECT,
    LEGACY_PARTIAL,
    INCORRECT;

    public static RecordedAttemptOutcome fromStored(String status) {
        if (status == null) {
            throw new IllegalArgumentException("Missing historical evaluation status");
        }
        return switch (status) {
            case "CORRECT" -> CORRECT;
            case "PARTIAL" -> LEGACY_PARTIAL;
            case "INCORRECT" -> INCORRECT;
            default -> throw new IllegalArgumentException("Unknown historical evaluation status");
        };
    }

    public static RecordedAttemptOutcome fromGrade(AttemptOutcome grade) {
        return valueOf(grade.name());
    }
}
