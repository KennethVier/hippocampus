package com.hippocampus.learning.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public record LearningObjective(
        UUID id,
        String objectiveText,
        String conceptKey,
        String displayName,
        Integer priority,
        LearningObjectiveStatus status,
        Instant createdAt,
        boolean visualIdentificationRequired) {

    public LearningObjective(UUID id, String objectiveText, String conceptKey, String displayName, Integer priority,
            LearningObjectiveStatus status, Instant createdAt) {
        this(id, objectiveText, conceptKey, displayName, priority, status, createdAt, false);
    }

    public static String visualConceptKey(String target) {
        return "visual:" + target.toLowerCase(java.util.Locale.ROOT);
    }

    public Optional<String> identificationTarget() {
        return Optional.ofNullable(displayName)
                .filter(name -> visualIdentificationRequired && visualConceptKey(name).equals(conceptKey));
    }

    public LearningObjective {
        Objects.requireNonNull(id, "id must not be null");
        Objects.requireNonNull(objectiveText, "objectiveText must not be null");
        Objects.requireNonNull(status, "status must not be null");
        Objects.requireNonNull(createdAt, "createdAt must not be null");
        if (objectiveText.isBlank()) {
            throw new IllegalArgumentException("objectiveText must not be blank");
        }
    }
}
