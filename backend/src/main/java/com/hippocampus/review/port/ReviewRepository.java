package com.hippocampus.review.port;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.review.domain.ReviewPolicy.Decision;
import com.hippocampus.review.domain.ReviewPolicy.Status;
import com.hippocampus.review.domain.ReviewRecord;

public interface ReviewRepository {
    // Both creation paths lock the same owner row before reading review state.
    void lockQueue(UUID ownerId);

    List<ReviewRecord> findDue(UUID ownerId, Instant now);

    List<ReviewRecord> findOwnedForRefresh(UUID ownerId);

    Optional<ReviewRecord> findOwnedForStart(UUID ownerId, UUID reviewId);

    List<ReviewRecord> findAwaitingPreparation(UUID ownerId);

    Optional<EvidenceEventType> findSupportingEventType(UUID ownerId, UUID reviewId, UUID missionId);

    void applyDecision(Decision decision, Instant now);

    void markStarted(ReviewRecord review, UUID missionId, Instant now);

    void finishLinked(UUID ownerId, UUID reviewId, UUID missionId, Status terminalStatus, Instant now);
}
