package com.hippocampus.learning.domain;

import java.util.Map;
import java.util.Objects;

public record LearningEvidenceSnapshot(
        Map<EvidenceDimension, EvidenceStrength> dimensions,
        Map<EvidenceDimension, EvidenceStrength> historicalDimensions) {

    public LearningEvidenceSnapshot {
        dimensions = Map.copyOf(dimensions);
        historicalDimensions = Map.copyOf(historicalDimensions);
    }

    public LearningEvidenceSnapshot(Map<EvidenceDimension, EvidenceStrength> dimensions) {
        this(dimensions, Map.of());
    }

    public EvidenceStrength strengthOf(EvidenceDimension dimension) {
        Objects.requireNonNull(dimension, "dimension must not be null");
        return dimensions.getOrDefault(dimension,
                historicalDimensions.getOrDefault(dimension, EvidenceStrength.INSUFFICIENT));
    }

    public EvidenceStrength currentStrengthOf(EvidenceDimension dimension) {
        Objects.requireNonNull(dimension, "dimension must not be null");
        return dimensions.getOrDefault(dimension, EvidenceStrength.INSUFFICIENT);
    }

    public boolean isAtLeast(EvidenceDimension dimension, EvidenceStrength minimum) {
        Objects.requireNonNull(minimum, "minimum must not be null");
        return strengthOf(dimension).compareTo(minimum) >= 0;
    }
}
