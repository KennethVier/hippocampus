package com.hippocampus.progress.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.progress.domain.EvidenceDimension;
import com.hippocampus.progress.domain.EvidenceState;
import com.hippocampus.progress.port.LearningEvidenceReader;

@Service
@Lazy
public class GetProgressUseCase {
    private final CurrentUser currentUser;
    private final LearningEvidenceReader evidence;

    public GetProgressUseCase(CurrentUser currentUser, LearningEvidenceReader evidence) {
        this.currentUser = currentUser;
        this.evidence = evidence;
    }

    @Transactional(readOnly = true)
    public List<Observation> execute() {
        return evidence.findOwnedProgress(currentUser.authenticatedUser().userId()).stream().map(row -> {
            var projection = row.evidence();
            var key = projection.projectionKey();
            return new Observation(key.topicId(), row.topicName(), key.subtopicId(), row.subtopicName(),
                    key.conceptKey(), key.dimension(), projection.state(),
                    projection.lastObservedAt(), projection.supportingEventCount());
        }).toList();
    }

    public record Observation(UUID topicId, String topicName, UUID subtopicId, String subtopicName,
            String conceptKey, EvidenceDimension dimension, EvidenceState state,
            Instant lastObservedAt, int supportingEventCount) {}
}
