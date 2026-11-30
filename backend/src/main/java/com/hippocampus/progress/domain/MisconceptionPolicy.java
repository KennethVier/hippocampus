package com.hippocampus.progress.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class MisconceptionPolicy {
    private static final int REQUIRED_ERRORS = 2;
    private static final int REQUIRED_CORRECTIONS = 2;
    // An error at the same instant as a success takes precedence over that success.
    private static final Comparator<EvidenceEvent> EVENT_ORDER = Comparator
            .comparing(EvidenceEvent::occurredAt)
            .thenComparing(event -> event.outcome() == EvidenceOutcome.CORRECT)
            .thenComparing(EvidenceEvent::id);

    /**
     * Replays the complete candidate history. Associations must come from a trusted source
     * that explicitly validated the event against this candidate. Unlinked outcomes are inert.
     */
    public Decision evaluate(Candidate candidate, List<EvidenceEvent> events, List<Association> associations) {
        Objects.requireNonNull(candidate, "candidate must not be null");
        Map<UUID, EvidenceEvent> eventsById = indexEvents(candidate, events);
        Map<UUID, ObservationKind> kindsByEvent = validateAssociations(candidate, eventsById, associations);
        List<EvidenceEvent> ordered = kindsByEvent.keySet().stream()
                .map(eventsById::get)
                .sorted(EVENT_ORDER)
                .toList();

        Set<UUID> errorActivities = new HashSet<>();
        Set<UUID> correctionActivities = new HashSet<>();
        List<EvidenceEvent> supportingEvents = new ArrayList<>();
        Status status = null;
        Rationale rationale = Rationale.NO_CANDIDATE_OBSERVATION;
        Instant latestErrorAt = null;
        Instant resolvedAt = null;
        for (EvidenceEvent event : ordered) {
            ObservationKind kind = kindsByEvent.get(event.id());
            if (kind == ObservationKind.TARGETED_CORRECTIVE_SUCCESS) {
                if (status != Status.ACTIVE || !event.occurredAt().isAfter(latestErrorAt)) {
                    continue;
                }
                correctionActivities.add(event.learningActivityId());
                if (correctionActivities.size() == REQUIRED_CORRECTIONS) {
                    status = Status.RESOLVED;
                    rationale = Rationale.TARGETED_CORRECTIONS;
                    resolvedAt = event.occurredAt();
                    supportingEvents.add(event);
                    break;
                }
                rationale = Rationale.ACTIVE_UNCHANGED;
            } else {
                if (kind == ObservationKind.CORROBORATING_ERROR) {
                    errorActivities.add(event.learningActivityId());
                    correctionActivities.clear();
                    latestErrorAt = event.occurredAt();
                }
                if (status == null) {
                    status = Status.POSSIBLE;
                    rationale = Rationale.CANDIDATE_OBSERVED;
                } else if (status == Status.POSSIBLE && errorActivities.size() == REQUIRED_ERRORS) {
                    status = Status.ACTIVE;
                    rationale = Rationale.CORROBORATING_ERRORS;
                } else {
                    rationale = status == Status.ACTIVE ? Rationale.ACTIVE_UNCHANGED : Rationale.POSSIBLE_UNCHANGED;
                }
            }
            supportingEvents.add(event);
        }
        return new Decision(candidate, Optional.ofNullable(status), rationale, supportingEvents,
                Optional.ofNullable(resolvedAt));
    }

    private static Map<UUID, EvidenceEvent> indexEvents(Candidate candidate, List<EvidenceEvent> events) {
        Objects.requireNonNull(events, "events must not be null");
        Map<UUID, EvidenceEvent> eventsById = new HashMap<>();
        for (EvidenceEvent event : events) {
            Objects.requireNonNull(event, "events must not contain null");
            if (!candidate.userId().equals(event.userId()) || !candidate.topicId().equals(event.topicId())) {
                throw new IllegalArgumentException("event must belong to the candidate's user and topic");
            }
            if (eventsById.putIfAbsent(event.id(), event) != null) {
                throw new IllegalArgumentException("duplicate event ID");
            }
        }
        return eventsById;
    }

    private static Map<UUID, ObservationKind> validateAssociations(
            Candidate candidate, Map<UUID, EvidenceEvent> eventsById, List<Association> associations) {
        Objects.requireNonNull(associations, "associations must not be null");
        Map<UUID, ObservationKind> kindsByEvent = new HashMap<>();
        Set<UUID> attemptIds = new HashSet<>();
        for (Association association : associations) {
            Objects.requireNonNull(association, "associations must not contain null");
            if (!candidate.id().equals(association.candidateId())) {
                throw new IllegalArgumentException("association must identify the evaluated candidate");
            }
            EvidenceEvent event = eventsById.get(association.eventId());
            if (event == null) {
                throw new IllegalArgumentException("association must reference a supplied event");
            }
            if (event.outcome() != association.kind().requiredOutcome) {
                throw new IllegalArgumentException("event outcome conflicts with its association");
            }
            if (kindsByEvent.putIfAbsent(event.id(), association.kind()) != null) {
                throw new IllegalArgumentException("duplicate association for an event");
            }
            if (!attemptIds.add(event.studentAttemptId())) {
                throw new IllegalArgumentException("duplicate associated attempt ID");
            }
        }
        return kindsByEvent;
    }

    public record Candidate(UUID id, UUID userId, UUID topicId) {
        public Candidate {
            Objects.requireNonNull(id, "id must not be null");
            Objects.requireNonNull(userId, "userId must not be null");
            Objects.requireNonNull(topicId, "topicId must not be null");
        }
    }

    public record Association(UUID eventId, UUID candidateId, ObservationKind kind) {
        public Association {
            Objects.requireNonNull(eventId, "eventId must not be null");
            Objects.requireNonNull(candidateId, "candidateId must not be null");
            Objects.requireNonNull(kind, "kind must not be null");
        }
    }

    public record Decision(
            Candidate candidate,
            Optional<Status> status,
            Rationale rationale,
            List<EvidenceEvent> supportingEvents,
            Optional<Instant> resolvedAt) {
        public Decision {
            supportingEvents = List.copyOf(supportingEvents);
        }
    }

    public enum ObservationKind {
        AMBIGUOUS_CANDIDATE(EvidenceOutcome.INCORRECT),
        CORROBORATING_ERROR(EvidenceOutcome.INCORRECT),
        TARGETED_CORRECTIVE_SUCCESS(EvidenceOutcome.CORRECT);

        private final EvidenceOutcome requiredOutcome;

        ObservationKind(EvidenceOutcome requiredOutcome) {
            this.requiredOutcome = requiredOutcome;
        }
    }

    public enum Status {
        POSSIBLE,
        ACTIVE,
        RESOLVED
    }

    public enum Rationale {
        NO_CANDIDATE_OBSERVATION,
        CANDIDATE_OBSERVED,
        POSSIBLE_UNCHANGED,
        CORROBORATING_ERRORS,
        ACTIVE_UNCHANGED,
        TARGETED_CORRECTIONS
    }
}
