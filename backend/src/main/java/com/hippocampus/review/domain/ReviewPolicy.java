package com.hippocampus.review.domain;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hippocampus.progress.domain.EvidenceDimension;
import com.hippocampus.progress.domain.EvidenceEvent;
import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.progress.domain.EvidenceObservation;
import com.hippocampus.progress.domain.EvidenceProjectionKey;
import com.hippocampus.progress.domain.EvidenceProjector;
import com.hippocampus.progress.domain.LearningEvidence;
import com.hippocampus.progress.domain.LearningEvidenceProjection;

public final class ReviewPolicy {
    private static final Comparator<EvidenceObservation> OBSERVATION_ORDER =
            Comparator.comparing(EvidenceObservation::occurredAt).thenComparing(EvidenceObservation::eventId);
    private static final Comparator<Decision> BY_ELIGIBILITY = Comparator.comparing(Decision::eligibleAt);
    private static final Comparator<Decision> BY_PRIORITY = Comparator.comparing(Decision::priority);
    private static final Comparator<Decision> DUE_ORDER = BY_PRIORITY.thenComparing(BY_ELIGIBILITY)
            .thenComparing(Decision::dimension);
    private static final Comparator<Decision> FUTURE_ORDER = BY_ELIGIBILITY.thenComparing(BY_PRIORITY)
            .thenComparing(Decision::dimension);

    private final Clock clock;
    private final EvidenceProjector projector = new EvidenceProjector();

    public ReviewPolicy(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
    }

    /**
     * Evaluates one target using complete event histories for the supplied projections.
     * History links identify the stored evidence that each review was based on.
     */
    public Optional<Decision> evaluate(Input input) {
        Objects.requireNonNull(input, "input must not be null");
        Instant now = clock.instant();
        Map<UUID, EvidenceObservation> events = indexEvents(input, now);
        Map<EvidenceDimension, List<EvidenceObservation>> observations =
                verifyProjections(input, events.values().stream().sorted(OBSERVATION_ORDER).toList());
        ReviewHistory history = resolveHistory(input, events, now);
        if (history.open() != null && history.open().status() == Status.IN_PROGRESS) {
            return Optional.empty();
        }

        List<Decision> candidates = new ArrayList<>();
        for (LearningEvidence projection : input.projections()) {
            EvidenceDimension dimension = projection.projectionKey().dimension();
            List<EvidenceObservation> supporting = observations.getOrDefault(dimension, List.of());
            if (supporting.isEmpty()) {
                continue;
            }
            Instant cancelledThrough = history.cancelledThrough().get(dimension);
            if (cancelledThrough == null || projection.lastObservedAt().isAfter(cancelledThrough)) {
                candidates.add(candidate(input.target(), projection, supporting, history.completedAt().get(dimension)));
            }
        }

        return candidates.stream().filter(decision -> !decision.eligibleAt().isAfter(now)).min(DUE_ORDER)
                .or(() -> candidates.stream().min(FUTURE_ORDER))
                .map(decision -> reuseOpenReview(decision, history.open()));
    }

    private static Map<UUID, EvidenceObservation> indexEvents(Input input, Instant now) {
        Map<UUID, EvidenceObservation> events = new HashMap<>();
        Set<UUID> attemptIds = new HashSet<>();
        for (EvidenceEvent event : input.events()) {
            input.target().requireScope(event.userId(), event.topicId(), event.subtopicId(), event.conceptKey());
            if (event.occurredAt().isAfter(now)) {
                throw new IllegalArgumentException("evidence observation must not be in the future");
            }
            EvidenceObservation observation = new EvidenceObservation(
                    event.id(), dimensionOf(event.eventType()), event.outcome(), event.occurredAt());
            if (events.putIfAbsent(event.id(), observation) != null) {
                throw new IllegalArgumentException("duplicate evidence event ID");
            }
            if (!attemptIds.add(event.studentAttemptId())) {
                throw new IllegalArgumentException("duplicate evidence attempt association");
            }
        }
        return events;
    }

    private Map<EvidenceDimension, List<EvidenceObservation>> verifyProjections(
            Input input, List<EvidenceObservation> orderedEvents) {
        Map<EvidenceDimension, List<EvidenceObservation>> observations = new EnumMap<>(EvidenceDimension.class);
        for (EvidenceObservation observation : orderedEvents) {
            observations.computeIfAbsent(observation.dimension(), ignored -> new ArrayList<>()).add(observation);
        }

        Set<UUID> projectionIds = new HashSet<>();
        Set<EvidenceDimension> dimensions = new HashSet<>();
        for (LearningEvidence projection : input.projections()) {
            EvidenceProjectionKey key = projection.projectionKey();
            input.target().requireScope(key.userId(), key.topicId(), key.subtopicId(), key.conceptKey());
            if (!projectionIds.add(projection.id()) || !dimensions.add(key.dimension())) {
                throw new IllegalArgumentException("conflicting evidence projection identities");
            }
            LearningEvidenceProjection expected = projector.project(
                    key.dimension(), observations.getOrDefault(key.dimension(), List.of()));
            if (projection.state() != expected.state()
                    || projection.supportingEventCount() != expected.supportingEventCount()
                    || !Objects.equals(projection.lastObservedAt(), expected.lastObservedAt())) {
                throw new IllegalArgumentException("evidence summary is inconsistent with its events");
            }
        }
        if (!dimensions.containsAll(observations.keySet())) {
            throw new IllegalArgumentException("evidence events are missing a projection");
        }
        return observations;
    }

    private static ReviewHistory resolveHistory(Input input, Map<UUID, EvidenceObservation> events, Instant now) {
        Map<EvidenceDimension, Instant> completedAt = new EnumMap<>(EvidenceDimension.class);
        Map<EvidenceDimension, Instant> cancelledThrough = new EnumMap<>(EvidenceDimension.class);
        Set<UUID> reviewIds = new HashSet<>();
        HistoryEntry open = null;
        for (HistoryEntry entry : input.history()) {
            if (!input.target().equals(entry.target())) {
                throw new IllegalArgumentException("review history must match the review target scope");
            }
            if (!reviewIds.add(entry.id())) {
                throw new IllegalArgumentException("duplicate review history ID");
            }
            EvidenceObservation latestLinked = latestLinkedObservation(entry, events);
            switch (entry.status()) {
                case COMPLETED -> {
                    Instant completion = entry.completedAt();
                    if (completion.isAfter(now) || completion.isBefore(latestLinked.occurredAt())) {
                        throw new IllegalArgumentException("review completion must follow its evidence and be observed");
                    }
                    if (completion.isBefore(entry.eligibleAt())) {
                        throw new IllegalArgumentException("review completion must not precede eligibility");
                    }
                    completedAt.merge(latestLinked.dimension(), completion, ReviewPolicy::later);
                }
                case CANCELLED -> cancelledThrough.merge(
                        latestLinked.dimension(), latestLinked.occurredAt(), ReviewPolicy::later);
                case PENDING, AVAILABLE, IN_PROGRESS -> {
                    if (open != null) {
                        throw new IllegalArgumentException("multiple open reviews for the review target");
                    }
                    if (entry.status() != Status.PENDING && entry.eligibleAt().isAfter(now)) {
                        throw new IllegalArgumentException("available or in-progress review must already be eligible");
                    }
                    open = entry;
                }
            }
        }
        return new ReviewHistory(open, completedAt, cancelledThrough);
    }

    private static EvidenceObservation latestLinkedObservation(
            HistoryEntry entry, Map<UUID, EvidenceObservation> events) {
        EvidenceObservation latest = null;
        for (UUID id : entry.supportingEventIds()) {
            EvidenceObservation observation = events.get(id);
            if (observation == null) {
                throw new IllegalArgumentException("review must link to supplied evidence");
            }
            if (latest != null && latest.dimension() != observation.dimension()) {
                throw new IllegalArgumentException("review evidence links must identify one dimension");
            }
            if (latest == null || OBSERVATION_ORDER.compare(observation, latest) > 0) {
                latest = observation;
            }
        }
        return latest;
    }

    private static Decision candidate(
            Target target, LearningEvidence projection, List<EvidenceObservation> observations, Instant completedAt) {
        EvidenceObservation latest = observations.getLast();
        Reason reason = switch (projection.state()) {
            // The verified projection is nonempty, so this state means the latest outcome was incorrect.
            case INSUFFICIENT_EVIDENCE -> Reason.RECENT_INCORRECT;
            case WEAK -> Reason.WEAK_EVIDENCE;
            case DEVELOPING -> Reason.DEVELOPING_EVIDENCE;
            case STRONG -> Reason.SPACED_RETENTION;
        };
        List<UUID> supportingIds = reason == Reason.SPACED_RETENTION
                ? List.of(observations.get(observations.size() - 2).eventId(), latest.eventId())
                : List.of(latest.eventId());
        Instant anchor = completedAt == null ? latest.occurredAt() : later(completedAt, latest.occurredAt());
        return new Decision(target, latest.dimension(), reason.priority, reason, anchor.plus(reason.interval),
                supportingIds, Optional.empty());
    }

    private static Decision reuseOpenReview(Decision decision, HistoryEntry open) {
        if (open == null) {
            return decision;
        }
        Instant eligibleAt = decision.eligibleAt();
        if (open.status() == Status.AVAILABLE && open.eligibleAt().isBefore(eligibleAt)) {
            eligibleAt = open.eligibleAt();
        }
        return new Decision(decision.target(), decision.dimension(), decision.priority(), decision.reason(),
                eligibleAt, decision.supportingEventIds(), Optional.of(open.id()));
    }

    private static Instant later(Instant first, Instant second) {
        return first.isAfter(second) ? first : second;
    }

    private static EvidenceDimension dimensionOf(EvidenceEventType type) {
        return switch (type) {
            case RETRIEVAL_ATTEMPT -> EvidenceDimension.RETRIEVAL;
            case UNDERSTANDING_ATTEMPT -> EvidenceDimension.UNDERSTANDING;
            case CONNECTION_ATTEMPT -> EvidenceDimension.CONNECTION;
            case APPLICATION_ATTEMPT -> EvidenceDimension.APPLICATION;
            case VISUAL_IDENTIFICATION -> EvidenceDimension.VISUAL_IDENTIFICATION;
        };
    }

    public record Target(UUID userId, UUID topicId, UUID subtopicId, String conceptKey) {
        public Target {
            Objects.requireNonNull(userId, "userId must not be null");
            Objects.requireNonNull(topicId, "topicId must not be null");
            if (conceptKey != null && conceptKey.isBlank()) {
                throw new IllegalArgumentException("conceptKey must not be blank");
            }
        }

        private void requireScope(UUID user, UUID topic, UUID subtopic, String concept) {
            if (!userId.equals(user) || !topicId.equals(topic)
                    || !Objects.equals(subtopicId, subtopic) || !Objects.equals(conceptKey, concept)) {
                throw new IllegalArgumentException("evidence must match the review target scope");
            }
        }
    }

    public record Input(
            Target target, List<LearningEvidence> projections, List<EvidenceEvent> events, List<HistoryEntry> history) {
        public Input {
            Objects.requireNonNull(target, "target must not be null");
            projections = List.copyOf(projections);
            events = List.copyOf(events);
            history = List.copyOf(history);
        }
    }

    public record HistoryEntry(
            UUID id, Target target, Status status, Instant eligibleAt, Instant completedAt, Set<UUID> supportingEventIds) {
        public HistoryEntry {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(target, "target must not be null");
            Objects.requireNonNull(status, "status must not be null");
            Objects.requireNonNull(eligibleAt, "eligibleAt must not be null");
            if ((status == Status.COMPLETED) != (completedAt != null)) {
                throw new IllegalArgumentException("only a completed review must have a completion timestamp");
            }
            supportingEventIds = Set.copyOf(supportingEventIds);
            if (supportingEventIds.isEmpty()) {
                throw new IllegalArgumentException("review history requires evidence links");
            }
        }
    }

    public record Decision(
            Target target, EvidenceDimension dimension, Priority priority, Reason reason, Instant eligibleAt,
            List<UUID> supportingEventIds, Optional<UUID> existingOpenReviewId) {
        public Decision {
            supportingEventIds = List.copyOf(supportingEventIds);
        }
    }

    public enum Status {
        PENDING, AVAILABLE, IN_PROGRESS, COMPLETED, CANCELLED
    }

    public enum Priority {
        HIGH, MEDIUM, LOW
    }

    // Provisional private-MVP pilot defaults.
    public enum Reason {
        RECENT_INCORRECT(Priority.HIGH, Duration.ofDays(1)),
        WEAK_EVIDENCE(Priority.HIGH, Duration.ofDays(1)),
        DEVELOPING_EVIDENCE(Priority.MEDIUM, Duration.ofDays(3)),
        SPACED_RETENTION(Priority.LOW, Duration.ofDays(7));

        private final Priority priority;
        private final Duration interval;

        Reason(Priority priority, Duration interval) {
            this.priority = priority;
            this.interval = interval;
        }
    }

    private record ReviewHistory(
            HistoryEntry open, Map<EvidenceDimension, Instant> completedAt,
            Map<EvidenceDimension, Instant> cancelledThrough) {}
}
