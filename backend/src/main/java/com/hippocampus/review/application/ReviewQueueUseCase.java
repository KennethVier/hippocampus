package com.hippocampus.review.application;

import static java.util.stream.Collectors.groupingBy;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.transaction.annotation.Transactional;

import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.progress.port.ReviewEvidenceHistory;
import com.hippocampus.review.domain.ReviewPolicy;
import com.hippocampus.review.domain.ReviewPolicy.Decision;
import com.hippocampus.review.domain.ReviewPolicy.Status;
import com.hippocampus.review.domain.ReviewPolicy.Target;
import com.hippocampus.review.domain.ReviewRecord;
import com.hippocampus.review.port.ReviewRepository;

public class ReviewQueueUseCase {
    private final CurrentUser currentUser;
    private final ReviewRepository reviews;
    private final ReviewEvidenceHistory evidence;
    private final Clock clock;

    public ReviewQueueUseCase(CurrentUser currentUser, ReviewRepository reviews, ReviewEvidenceHistory evidence,
            Clock clock) {
        this.currentUser = currentUser;
        this.reviews = reviews;
        this.evidence = evidence;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<QueueItem> listDue() {
        return reviews.findDue(currentUser.authenticatedUser().userId(), clock.instant()).stream()
                .map(ReviewQueueUseCase::queueItem).toList();
    }

    @Transactional
    public List<QueueItem> refresh() {
        UUID ownerId = currentUser.authenticatedUser().userId();
        reviews.lockQueue(ownerId);
        var historyByTarget = reviews.findOwnedForRefresh(ownerId).stream()
                .collect(groupingBy(ReviewRecord::target));
        var snapshot = evidence.findOwnedSnapshot(ownerId);
        Instant now = clock.instant();
        var policy = new ReviewPolicy(Clock.fixed(now, clock.getZone()));
        var eventsByTarget = snapshot.events().stream().collect(groupingBy(event ->
                new Target(event.userId(), event.topicId(), event.subtopicId(), event.conceptKey())));
        var projectionsByTarget = snapshot.projections().stream().collect(groupingBy(projection -> {
            var key = projection.projectionKey();
            return new Target(key.userId(), key.topicId(), key.subtopicId(), key.conceptKey());
        }));

        projectionsByTarget.forEach((target, projections) -> {
            var history = historyByTarget.getOrDefault(target, List.of());
            if (!target.userId().equals(ownerId) || history.stream().anyMatch(review -> !review.hasPolicyHistory(now))) {
                return;
            }
            var input = new ReviewPolicy.Input(target, projections, eventsByTarget.getOrDefault(target, List.of()),
                    history.stream().map(ReviewRecord::historyEntry).toList());
            policy.evaluate(input).filter(decision -> changed(decision, history, now))
                    .ifPresent(decision -> reviews.applyDecision(decision, now));
        });
        return reviews.findDue(ownerId, now).stream().map(ReviewQueueUseCase::queueItem).toList();
    }

    @Transactional(readOnly = true)
    public List<RecoveryItem> findAwaitingPreparation() {
        return reviews.findAwaitingPreparation(currentUser.authenticatedUser().userId()).stream()
                .map(review -> new RecoveryItem(review.id(), review.missionId(), review.topicName(),
                        review.subtopicName(), review.target().conceptKey()))
                .toList();
    }

    private static QueueItem queueItem(ReviewRecord review) {
        return new QueueItem(review.id(), review.target().topicId(), review.topicName(),
                review.target().subtopicId(), review.subtopicName(), review.target().conceptKey(),
                review.reason().name(), review.priority().name(), review.eligibleAt(),
                review.supportingEventType() == EvidenceEventType.VISUAL_IDENTIFICATION
                        ? ReviewRecord.VISUAL_ASSESSMENT_UNSUPPORTED.value() : null);
    }

    public record QueueItem(UUID id, UUID topicId, String topicName, UUID subtopicId, String subtopicName,
            String conceptKey, String reason, String priority, Instant eligibleAt, String startUnavailableReason) {}

    public record RecoveryItem(UUID reviewId, UUID missionId, String topicName, String subtopicName,
            String conceptKey) {}

    private static boolean changed(Decision decision, List<ReviewRecord> history, Instant now) {
        if (decision.existingOpenReviewId().isEmpty()) {
            return true;
        }
        UUID id = decision.existingOpenReviewId().orElseThrow();
        ReviewRecord open = history.stream().filter(review -> review.id().equals(id)).findFirst().orElseThrow();
        Status status = decision.eligibleAt().isAfter(now) ? Status.PENDING : Status.AVAILABLE;
        return open.status() != status || open.priority() != decision.priority() || open.reason() != decision.reason()
                || !open.eligibleAt().equals(decision.eligibleAt())
                || !open.supportingEventIds().equals(Set.copyOf(decision.supportingEventIds()));
    }
}
