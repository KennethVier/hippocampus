package com.hippocampus.review.domain;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.review.domain.ReviewPolicy.HistoryEntry;
import com.hippocampus.review.domain.ReviewPolicy.Priority;
import com.hippocampus.review.domain.ReviewPolicy.Reason;
import com.hippocampus.review.domain.ReviewPolicy.Status;
import com.hippocampus.review.domain.ReviewPolicy.Target;
import com.hippocampus.shared.domain.error.DomainConflictException;
import com.hippocampus.shared.domain.error.ErrorCode;

public record ReviewRecord(
        UUID id, Target target, String topicName, String subtopicName, Status status,
        Priority priority, Reason reason, Instant eligibleAt, Instant scheduledAt, Instant completedAt,
        Instant createdAt, Instant updatedAt, UUID missionId, Set<UUID> supportingEventIds,
        EvidenceEventType supportingEventType) {

    public static final ErrorCode VISUAL_ASSESSMENT_UNSUPPORTED = new ErrorCode("REVIEW_VISUAL_ASSESSMENT_UNSUPPORTED");

    public static DomainConflictException visualAssessmentUnsupported() {
        return new DomainConflictException(VISUAL_ASSESSMENT_UNSUPPORTED,
                "Visual identification is unavailable for review missions in the private MVP.");
    }

    public ReviewRecord {
        supportingEventIds = Set.copyOf(supportingEventIds);
    }

    public boolean due(Instant now) {
        return status == Status.AVAILABLE && missionId == null && reason != null
                && completedAt == null && !eligibleAt.isAfter(now) && !supportingEventIds.isEmpty();
    }

    public boolean hasPolicyHistory(Instant now) {
        return !supportingEventIds.isEmpty()
                && (status == Status.COMPLETED) == (completedAt != null)
                && ((status != Status.AVAILABLE && status != Status.IN_PROGRESS) || !eligibleAt.isAfter(now));
    }

    public HistoryEntry historyEntry() {
        return new HistoryEntry(id, target, status, eligibleAt, completedAt, supportingEventIds);
    }
}
