package com.hippocampus.learning.port;

import com.hippocampus.learning.domain.StudyMission;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.hippocampus.learning.domain.SourceReadiness;

/**
 * Resolves source scopes that an authenticated learner may freeze into a new
 * Study Mission.
 */
public interface StudyMissionSourceCatalog {

    Optional<Resolution> resolve(UUID ownerId, UUID topicId, List<SourceSelection> selections);

    Resolution resolveForTopic(UUID ownerId, UUID topicId);

    default Optional<Resolution> resolveFrozen(StudyMission mission) {
        var selections = mission.materials().stream().map(material ->
                new SourceSelection(material.materialId(), material.documentNodeId())).toList();
        return resolve(mission.userId(), mission.topicId(), selections).filter(result ->
                result.sources().size() == selections.size() && result.sources().stream().allMatch(source ->
                    mission.materials().stream().anyMatch(material -> material.materialId().equals(source.materialId())
                            && material.materialVersionId().equals(source.materialVersionId())
                            && Objects.equals(material.documentNodeId(), source.documentNodeId()))));
    }

    enum VisualCapability { SUPPORTED, LIMITED, UNASSESSED, UNAVAILABLE }

    record SourceSelection(UUID materialId, UUID documentNodeId) {
        public SourceSelection {
            Objects.requireNonNull(materialId, "materialId must not be null");
        }
    }

    record ResolvedSource(
            UUID materialId,
            UUID materialVersionId,
            UUID documentNodeId,
            SourceReadiness readiness,
            boolean groundedTextAvailable,
            VisualCapability visualCapability) {
        public ResolvedSource(UUID materialId, UUID materialVersionId, UUID documentNodeId, SourceReadiness readiness,
                boolean groundedTextAvailable, boolean visualAvailable, boolean visualReliable) {
            this(materialId, materialVersionId, documentNodeId, readiness, groundedTextAvailable,
                    visualReliable ? VisualCapability.SUPPORTED : visualAvailable ? VisualCapability.UNASSESSED : VisualCapability.UNAVAILABLE);
        }

        public boolean visualAvailable() { return visualCapability != VisualCapability.UNAVAILABLE; }
        public boolean visualReliable() { return visualCapability == VisualCapability.SUPPORTED; }

        public ResolvedSource {
            Objects.requireNonNull(materialId, "materialId must not be null");
            Objects.requireNonNull(materialVersionId, "materialVersionId must not be null");
            Objects.requireNonNull(visualCapability);
            Objects.requireNonNull(readiness, "readiness must not be null");
        }
    }

    record Resolution(List<ResolvedSource> sources) {
        public Resolution {
            sources = List.copyOf(Objects.requireNonNull(sources, "sources must not be null"));
        }
    }
}
