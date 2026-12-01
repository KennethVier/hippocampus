package com.hippocampus.progress.port;

import java.util.List;
import java.util.UUID;

import com.hippocampus.progress.domain.EvidenceEvent;
import com.hippocampus.progress.domain.LearningEvidence;

public interface ReviewEvidenceHistory {
    Snapshot findOwnedSnapshot(UUID ownerId);

    record Snapshot(List<LearningEvidence> projections, List<EvidenceEvent> events) {
        public Snapshot {
            projections = List.copyOf(projections);
            events = List.copyOf(events);
        }
    }
}
