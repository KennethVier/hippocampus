package com.hippocampus.learning.application;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionOperations;

import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.learning.domain.StudyMission;
import com.hippocampus.learning.domain.StudyMissionStatus;
import com.hippocampus.learning.port.StudyMissionRepository;
import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.review.domain.ReviewPolicy.Status;
import com.hippocampus.review.domain.ReviewRecord;
import com.hippocampus.review.port.ReviewRepository;
import com.hippocampus.shared.application.error.ApplicationNotFoundException;
import com.hippocampus.shared.domain.error.DomainConflictException;
import com.hippocampus.shared.domain.error.ErrorCode;

public class StartReviewUseCase {
    private final CurrentUser currentUser;
    private final ReviewRepository reviews;
    private final StudyMissionRepository missions;
    private final StartStudyMissionUseCase startMission;
    private final MaterializeLearningActivityUseCase materialize;
    private final TransactionOperations transaction;
    private final Clock clock;

    public StartReviewUseCase(CurrentUser currentUser, ReviewRepository reviews, StudyMissionRepository missions,
            StartStudyMissionUseCase startMission, MaterializeLearningActivityUseCase materialize,
            TransactionOperations transaction, Clock clock) {
        this.currentUser = currentUser;
        this.reviews = reviews;
        this.missions = missions;
        this.startMission = startMission;
        this.materialize = materialize;
        this.transaction = transaction;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.NEVER)
    public UUID execute(UUID reviewId) {
        UUID ownerId = currentUser.authenticatedUser().userId();
        StudyMission mission = transaction.execute(status -> linkMission(ownerId, reviewId));
        if (mission.status() == StudyMissionStatus.ACTIVE && mission.activities().isEmpty()) {
            try {
                materialize.executeInitialReviewActivity(new MaterializeLearningActivityUseCase.Command(
                        mission.id(), startMission.initialReviewAction(mission)));
            } catch (ActivityMaterializationException failure) {
                switch (failure.reason()) {
                    case STALE_MISSION, MISSION_NOT_ACTIVE, UNFINISHED_CURRENT_ACTIVITY -> {
                        // Another request already prepared or changed the linked mission.
                        var current = missions.findOwnedById(mission.id(), ownerId).orElseThrow();
                        if (current.status() == StudyMissionStatus.ACTIVE && current.activities().isEmpty()) {
                            throw failure;
                        }
                    }
                    default -> throw failure;
                }
            }
        }
        return mission.id();
    }

    private StudyMission linkMission(UUID ownerId, UUID reviewId) {
        reviews.lockQueue(ownerId);
        var review = reviews.findOwnedForStart(ownerId, reviewId).orElseThrow(() ->
                new ApplicationNotFoundException(new ErrorCode("REVIEW_NOT_FOUND"), "Review was not found."));
        if (review.supportingEventType() == EvidenceEventType.VISUAL_IDENTIFICATION
                && (review.status() == Status.IN_PROGRESS || review.due(clock.instant()))) {
            throw ReviewRecord.visualAssessmentUnsupported();
        }
        if (review.status() == Status.IN_PROGRESS && review.missionId() != null) {
            StudyMission mission = missions.findOwnedById(review.missionId(), ownerId).orElseThrow();
            if (!reviewId.equals(mission.reviewRecordId()) || !review.target().topicId().equals(mission.topicId())
                    || !Objects.equals(review.target().subtopicId(), mission.subtopicId())
                    || mission.objectives().size() != 1
                    || !Objects.equals(review.target().conceptKey(), mission.objectives().getFirst().conceptKey())) {
                throw notAvailable();
            }
            if (mission.status() == StudyMissionStatus.PAUSED || mission.status() == StudyMissionStatus.ACTIVE) {
                return mission;
            }
        }
        Instant now = clock.instant();
        if (!review.due(now)) {
            throw notAvailable();
        }
        var result = startMission.startReview(review);
        reviews.markStarted(review, result.mission().id(), now);
        return result.mission();
    }

    private static DomainConflictException notAvailable() {
        return new DomainConflictException(new ErrorCode("REVIEW_NOT_AVAILABLE"), "Review is not available.");
    }

}
