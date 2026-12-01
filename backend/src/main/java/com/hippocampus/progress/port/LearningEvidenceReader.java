package com.hippocampus.progress.port;

import java.util.List;
import java.util.UUID;

import com.hippocampus.progress.domain.LearningEvidence;

public interface LearningEvidenceReader {
    List<NamedEvidence> findOwnedProgress(UUID ownerId);

    List<LearningEvidence> findOwnedTarget(UUID ownerId, UUID topicId, UUID subtopicId, String conceptKey);

    record NamedEvidence(LearningEvidence evidence, String topicName, String subtopicName) {}
}
