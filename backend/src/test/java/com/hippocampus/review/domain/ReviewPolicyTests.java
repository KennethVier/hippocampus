package com.hippocampus.review.domain;

import static com.hippocampus.progress.domain.EvidenceDimension.APPLICATION;
import static com.hippocampus.progress.domain.EvidenceDimension.RETRIEVAL;
import static com.hippocampus.progress.domain.EvidenceDimension.UNDERSTANDING;
import static com.hippocampus.progress.domain.EvidenceEventType.APPLICATION_ATTEMPT;
import static com.hippocampus.progress.domain.EvidenceEventType.RETRIEVAL_ATTEMPT;
import static com.hippocampus.progress.domain.EvidenceEventType.UNDERSTANDING_ATTEMPT;
import static com.hippocampus.progress.domain.EvidenceOutcome.CORRECT;
import static com.hippocampus.progress.domain.EvidenceOutcome.INCORRECT;
import static com.hippocampus.progress.domain.EvidenceOutcome.PARTIAL;
import static java.time.temporal.ChronoUnit.DAYS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import com.hippocampus.progress.domain.EvidenceDimension;
import com.hippocampus.progress.domain.EvidenceEvent;
import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.progress.domain.EvidenceOutcome;
import com.hippocampus.progress.domain.EvidenceProjectionKey;
import com.hippocampus.progress.domain.EvidenceState;
import com.hippocampus.progress.domain.LearningEvidence;
import com.hippocampus.review.domain.ReviewPolicy.Decision;
import com.hippocampus.review.domain.ReviewPolicy.HistoryEntry;
import com.hippocampus.review.domain.ReviewPolicy.Input;
import com.hippocampus.review.domain.ReviewPolicy.Priority;
import com.hippocampus.review.domain.ReviewPolicy.Reason;
import com.hippocampus.review.domain.ReviewPolicy.Status;
import com.hippocampus.review.domain.ReviewPolicy.Target;

class ReviewPolicyTests {
    private static final Instant OBSERVED = Instant.parse("2026-10-05T12:00:00Z");
    private static final Target TARGET = new Target(id(100), id(101), id(102), "nerve-injury");

    @Test
    void noEvidenceProducesNoReview() {
        ReviewPolicy policy = policyAt(OBSERVED);
        assertThat(policy.evaluate(input(List.of(), List.of()))).isEmpty();
        assertThat(policy.evaluate(input(List.of(projection(RETRIEVAL, EvidenceState.INSUFFICIENT_EVIDENCE)),
                List.of()))).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "INCORRECT, INSUFFICIENT_EVIDENCE, HIGH, RECENT_INCORRECT, 1",
            "PARTIAL, WEAK, HIGH, WEAK_EVIDENCE, 1",
            "CORRECT, DEVELOPING, MEDIUM, DEVELOPING_EVIDENCE, 3"
    })
    void schedulesFromLatestPerformanceIncludingHistoricalPartial(
            EvidenceOutcome outcome, EvidenceState state, Priority priority, Reason reason, long days) {
        EvidenceEvent earlier = event(1, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED.minus(1, DAYS));
        EvidenceEvent latest = event(2, RETRIEVAL_ATTEMPT, outcome, OBSERVED);
        Input input = input(List.of(projection(RETRIEVAL, state, earlier, latest)), List.of(earlier, latest));

        assertThat(decide(OBSERVED, input)).isEqualTo(new Decision(
                TARGET, RETRIEVAL, priority, reason, OBSERVED.plus(days, DAYS),
                List.of(latest.id()), Optional.empty()));
    }

    @Test
    void strongEvidenceUsesTheTwoLatestSuccessesAndEventuallyBecomesDue() {
        EvidenceEvent older = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minusSeconds(2));
        EvidenceEvent preceding = event(2, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minusSeconds(1));
        EvidenceEvent latest = event(3, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        LearningEvidence strong = projection(RETRIEVAL, EvidenceState.STRONG, older, preceding, latest);
        Input strongOnly = input(List.of(strong), List.of(older, preceding, latest));
        Instant retentionDueAt = OBSERVED.plus(7, DAYS);
        Decision retention = new Decision(TARGET, RETRIEVAL, Priority.LOW, Reason.SPACED_RETENTION,
                retentionDueAt, List.of(preceding.id(), latest.id()), Optional.empty());

        assertThat(decide(OBSERVED, strongOnly)).isEqualTo(retention);
        assertThat(decide(retentionDueAt.plus(1, DAYS), strongOnly)).isEqualTo(retention);

        EvidenceEvent developing = event(4, APPLICATION_ATTEMPT, CORRECT, retentionDueAt.minus(2, DAYS));
        Input both = input(List.of(strong, projection(APPLICATION, EvidenceState.DEVELOPING, developing)),
                List.of(older, preceding, latest, developing));
        assertThat(decide(retentionDueAt, both)).isEqualTo(retention);
        assertThat(decide(retentionDueAt.plus(1, DAYS), both).dimension()).isEqualTo(APPLICATION);
    }

    @Test
    void higherPriorityCandidateWinsAtItsExactEligibilityBoundary() {
        EvidenceEvent correct = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minus(3, DAYS));
        EvidenceEvent incorrect = event(2, APPLICATION_ATTEMPT, INCORRECT, OBSERVED);
        Input input = input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, correct),
                        projection(APPLICATION, EvidenceState.INSUFFICIENT_EVIDENCE, incorrect)),
                List.of(correct, incorrect));
        Instant incorrectDueAt = OBSERVED.plus(1, DAYS);

        assertThat(decide(incorrectDueAt.minusNanos(1), input).dimension()).isEqualTo(RETRIEVAL);
        assertThat(decide(incorrectDueAt, input).dimension()).isEqualTo(APPLICATION);
    }

    @Test
    void newIncorrectEvidenceReplacesThePreviouslyScheduledReasonAndDate() {
        EvidenceEvent correct = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        EvidenceEvent incorrect = event(2, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED.plusSeconds(1));
        Input before = input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, correct)), List.of(correct));
        Input after = input(List.of(projection(RETRIEVAL, EvidenceState.INSUFFICIENT_EVIDENCE, correct, incorrect)),
                List.of(correct, incorrect));

        assertThat(decide(OBSERVED, before).eligibleAt()).isEqualTo(OBSERVED.plus(3, DAYS));
        assertThat(decide(incorrect.occurredAt(), after)).isEqualTo(
                new Decision(TARGET, RETRIEVAL, Priority.HIGH, Reason.RECENT_INCORRECT,
                        incorrect.occurredAt().plus(1, DAYS), List.of(incorrect.id()), Optional.empty()));
    }

    @ParameterizedTest
    @CsvSource({
            "RETRIEVAL_ATTEMPT, RETRIEVAL",
            "UNDERSTANDING_ATTEMPT, UNDERSTANDING",
            "CONNECTION_ATTEMPT, CONNECTION",
            "APPLICATION_ATTEMPT, APPLICATION",
            "VISUAL_IDENTIFICATION, VISUAL_IDENTIFICATION"
    })
    void mapsEachPersistedEventTypeToItsDimension(EvidenceEventType eventType, EvidenceDimension dimension) {
        EvidenceEvent event = event(1, eventType, CORRECT, OBSERVED);
        assertThat(decide(OBSERVED, input(List.of(projection(dimension, EvidenceState.DEVELOPING, event)),
                List.of(event))).dimension()).isEqualTo(dimension);
    }

    @Test
    void ranksFutureCandidatesByEligibilityThenPriorityAndDueCandidatesByPriorityThenEligibility() {
        EvidenceEvent correctDueAtObserved = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minus(3, DAYS));
        EvidenceEvent errorDueAtObserved = event(2, APPLICATION_ATTEMPT, INCORRECT, OBSERVED.minus(1, DAYS));
        EvidenceEvent earlierError = event(3, UNDERSTANDING_ATTEMPT, INCORRECT, OBSERVED.minus(2, DAYS));
        Input tiedFuture = input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, correctDueAtObserved),
                        projection(APPLICATION, EvidenceState.INSUFFICIENT_EVIDENCE, errorDueAtObserved)),
                List.of(correctDueAtObserved, errorDueAtObserved));
        Input twoDue = input(List.of(projection(APPLICATION, EvidenceState.INSUFFICIENT_EVIDENCE, errorDueAtObserved),
                        projection(UNDERSTANDING, EvidenceState.INSUFFICIENT_EVIDENCE, earlierError)),
                List.of(errorDueAtObserved, earlierError));

        EvidenceEvent futureCorrect = event(4, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minus(2, DAYS).minusSeconds(1));
        EvidenceEvent futureError = event(5, APPLICATION_ATTEMPT, INCORRECT, OBSERVED);
        Input future = input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, futureCorrect),
                        projection(APPLICATION, EvidenceState.INSUFFICIENT_EVIDENCE, futureError)),
                List.of(futureCorrect, futureError));

        assertThat(decide(OBSERVED.minusSeconds(1), tiedFuture).dimension()).isEqualTo(APPLICATION);
        assertThat(decide(OBSERVED, twoDue).dimension()).isEqualTo(UNDERSTANDING);
        assertThat(decide(OBSERVED, future).dimension()).isEqualTo(RETRIEVAL);
    }

    @Test
    void tieBreakingAndSupportingEvidenceAreIndependentOfInputOrder() {
        EvidenceEvent lowerId = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        EvidenceEvent higherId = event(2, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED);
        EvidenceEvent other = event(3, APPLICATION_ATTEMPT, INCORRECT, OBSERVED);
        List<EvidenceEvent> events = List.of(higherId, other, lowerId);
        List<LearningEvidence> projections = List.of(
                projection(APPLICATION, EvidenceState.INSUFFICIENT_EVIDENCE, other),
                projection(RETRIEVAL, EvidenceState.INSUFFICIENT_EVIDENCE, lowerId, higherId));
        Instant now = OBSERVED.plus(1, DAYS);

        Decision decision = decide(now, input(projections, events));

        assertThat(decision.dimension()).isEqualTo(RETRIEVAL);
        assertThat(decision.supportingEventIds()).containsExactly(higherId.id());
        assertThat(decide(now, input(projections.reversed(), events.reversed()))).isEqualTo(decision);
    }

    @Test
    void completionAnchorsOnlyItsLinkedDimensionWithoutImplyingMasteryOrReopeningTheRecord() {
        EvidenceEvent retrieval = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        EvidenceEvent application = event(2, APPLICATION_ATTEMPT, CORRECT, OBSERVED);
        Instant completion = OBSERVED.plus(4, DAYS);
        HistoryEntry completed = history(1, Status.COMPLETED, OBSERVED.plus(3, DAYS), completion, retrieval);
        LearningEvidence retrievalEvidence = projection(RETRIEVAL, EvidenceState.DEVELOPING, retrieval);
        Input retrievalOnly = input(List.of(retrievalEvidence), List.of(retrieval), completed);
        Input both = input(List.of(retrievalEvidence, projection(APPLICATION, EvidenceState.DEVELOPING, application)),
                List.of(application, retrieval), completed);

        assertThat(decide(completion, retrievalOnly)).isEqualTo(new Decision(
                TARGET, RETRIEVAL, Priority.MEDIUM, Reason.DEVELOPING_EVIDENCE, completion.plus(3, DAYS),
                List.of(retrieval.id()), Optional.empty()));
        assertThat(decide(completion, both).eligibleAt()).isEqualTo(OBSERVED.plus(3, DAYS));
        assertThat(decide(completion, both).dimension()).isEqualTo(APPLICATION);
    }

    @Test
    void newerEvidenceTakesPrecedenceOverEarlierCompletionAsTheAnchor() {
        EvidenceEvent reviewed = event(1, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED);
        Instant completion = OBSERVED.plus(2, DAYS);
        EvidenceEvent newError = event(2, RETRIEVAL_ATTEMPT, INCORRECT, completion.plusSeconds(1));
        Input input = input(List.of(projection(RETRIEVAL, EvidenceState.INSUFFICIENT_EVIDENCE, reviewed, newError)),
                List.of(reviewed, newError), history(1, Status.COMPLETED, OBSERVED.plus(1, DAYS), completion, reviewed));

        assertThat(decide(newError.occurredAt(), input).eligibleAt()).isEqualTo(newError.occurredAt().plus(1, DAYS));
    }

    @Test
    void cancellationSuppressesOnlyItsLinkedDimensionUntilAStrictlyNewerObservation() {
        EvidenceEvent reviewed = event(1, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED);
        EvidenceEvent sameTime = event(2, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED);
        EvidenceEvent application = event(3, APPLICATION_ATTEMPT, CORRECT, OBSERVED);
        HistoryEntry cancelled = history(1, Status.CANCELLED, OBSERVED.plus(1, DAYS), null, reviewed);
        LearningEvidence suppressed = projection(RETRIEVAL, EvidenceState.INSUFFICIENT_EVIDENCE, reviewed, sameTime);
        Input retrievalOnly = input(List.of(suppressed), List.of(reviewed, sameTime), cancelled);
        Input both = input(List.of(suppressed, projection(APPLICATION, EvidenceState.DEVELOPING, application)),
                List.of(reviewed, sameTime, application), cancelled);

        assertThat(policyAt(OBSERVED).evaluate(retrievalOnly)).isEmpty();
        assertThat(decide(OBSERVED, both).dimension()).isEqualTo(APPLICATION);

        EvidenceEvent newer = event(4, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED.plusSeconds(1));
        Input after = input(List.of(projection(RETRIEVAL, EvidenceState.INSUFFICIENT_EVIDENCE,
                        reviewed, sameTime, newer)), List.of(reviewed, newer, sameTime), cancelled);

        assertThat(decide(newer.occurredAt(), after)).isEqualTo(new Decision(
                TARGET, RETRIEVAL, Priority.HIGH, Reason.RECENT_INCORRECT, newer.occurredAt().plus(1, DAYS),
                List.of(newer.id()), Optional.empty()));
    }

    @Test
    void usesMostRecentCompletionRegardlessOfHistoryOrder() {
        EvidenceEvent event = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        Instant dueAt = OBSERVED.plus(3, DAYS);
        Instant now = OBSERVED.plus(9, DAYS);
        HistoryEntry older = history(1, Status.COMPLETED, dueAt, OBSERVED.plus(4, DAYS), event);
        HistoryEntry newer = history(2, Status.COMPLETED, dueAt, OBSERVED.plus(8, DAYS), event);
        List<LearningEvidence> evidence = List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, event));

        Decision decision = decide(now, input(evidence, List.of(event), newer, older));

        assertThat(decision.eligibleAt()).isEqualTo(newer.completedAt().plus(3, DAYS));
        assertThat(decide(now, input(evidence, List.of(event), older, newer))).isEqualTo(decision);
    }

    @ParameterizedTest
    @CsvSource({"PENDING, 8", "AVAILABLE, 1"})
    void reusesOpenReviewAndPreservesAvailability(Status status, long eligibleAfterDays) {
        EvidenceEvent incorrect = event(1, RETRIEVAL_ATTEMPT, INCORRECT, OBSERVED);
        Instant now = OBSERVED.plus(1, DAYS);
        EvidenceEvent firstCorrect = event(2, RETRIEVAL_ATTEMPT, CORRECT, now.minusSeconds(1));
        EvidenceEvent latest = event(3, RETRIEVAL_ATTEMPT, CORRECT, now);
        HistoryEntry open = history(1, status, now, null, incorrect);
        Input input = input(List.of(projection(RETRIEVAL, EvidenceState.STRONG, incorrect, firstCorrect, latest)),
                List.of(incorrect, firstCorrect, latest), open);

        assertThat(decide(now, input)).isEqualTo(new Decision(TARGET, RETRIEVAL, Priority.LOW,
                Reason.SPACED_RETENTION, OBSERVED.plus(eligibleAfterDays, DAYS),
                List.of(firstCorrect.id(), latest.id()), Optional.of(open.id())));
    }

    @Test
    void inProgressPreventsACompetingReviewAcrossDimensions() {
        EvidenceEvent retrieval = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        EvidenceEvent application = event(2, APPLICATION_ATTEMPT, INCORRECT, OBSERVED);
        Instant now = OBSERVED.plus(4, DAYS);
        HistoryEntry inProgress = history(1, Status.IN_PROGRESS, OBSERVED.plus(3, DAYS), null, retrieval);
        Input input = input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, retrieval),
                        projection(APPLICATION, EvidenceState.INSUFFICIENT_EVIDENCE, application)),
                List.of(retrieval, application), inProgress);

        assertThat(policyAt(now).evaluate(input)).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(value = Status.class, names = {"AVAILABLE", "IN_PROGRESS"})
    void rejectsActiveReviewBeforeEligibility(Status status) {
        EvidenceEvent event = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minus(3, DAYS));
        HistoryEntry history = history(1, status, OBSERVED.plusNanos(1), null, event);

        rejects(input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, event)), List.of(event), history),
                "must already be eligible");
    }

    @Test
    void acceptsInProgressReviewAtExactEligibility() {
        EvidenceEvent event = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minus(3, DAYS));
        HistoryEntry history = history(1, Status.IN_PROGRESS, OBSERVED, null, event);
        Input input = input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, event)), List.of(event), history);

        assertThat(policyAt(OBSERVED).evaluate(input)).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("otherTargets")
    void rejectsMismatchedScopeForEvidenceAndReviewHistory(Target otherTarget) {
        EvidenceEvent validEvent = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        LearningEvidence validProjection = projection(RETRIEVAL, EvidenceState.DEVELOPING, validEvent);
        EvidenceEvent otherEvent = event(otherTarget, 1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        LearningEvidence otherProjection = projection(otherTarget, id(200), RETRIEVAL,
                EvidenceState.DEVELOPING, 1, OBSERVED);
        HistoryEntry otherHistory = new HistoryEntry(id(300), otherTarget, Status.PENDING,
                OBSERVED.plus(3, DAYS), null, Set.of(validEvent.id()));

        rejects(input(List.of(validProjection), List.of(otherEvent)), "scope");
        rejects(input(List.of(otherProjection), List.of(validEvent)), "scope");
        rejects(input(List.of(validProjection), List.of(validEvent), otherHistory), "scope");
    }

    private static Stream<Target> otherTargets() {
        return Stream.of(
                new Target(id(999), TARGET.topicId(), TARGET.subtopicId(), TARGET.conceptKey()),
                new Target(TARGET.userId(), id(999), TARGET.subtopicId(), TARGET.conceptKey()),
                new Target(TARGET.userId(), TARGET.topicId(), id(999), TARGET.conceptKey()),
                new Target(TARGET.userId(), TARGET.topicId(), null, TARGET.conceptKey()),
                new Target(TARGET.userId(), TARGET.topicId(), TARGET.subtopicId(), "other-concept"),
                new Target(TARGET.userId(), TARGET.topicId(), TARGET.subtopicId(), null));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "nerve-injury")
    void acceptsAbsentSubtopicAndOptionalConcept(String conceptKey) {
        Target target = new Target(TARGET.userId(), TARGET.topicId(), null, conceptKey);
        EvidenceEvent event = event(target, 1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        LearningEvidence projection = projection(target, id(200), RETRIEVAL, EvidenceState.DEVELOPING, 1, OBSERVED);
        Instant dueAt = OBSERVED.plus(3, DAYS);
        HistoryEntry open = new HistoryEntry(id(300), target, Status.PENDING, dueAt, null, Set.of(event.id()));

        assertThat(decide(OBSERVED, new Input(target, List.of(projection), List.of(event), List.of(open))))
                .isEqualTo(new Decision(target, RETRIEVAL, Priority.MEDIUM, Reason.DEVELOPING_EVIDENCE,
                        dueAt, List.of(event.id()), Optional.of(open.id())));
    }

    @Test
    void rejectsDuplicateEventIdsAndAttemptAssociationsAcrossDimensions() {
        EvidenceEvent retrieval = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        EvidenceEvent duplicateId = event(1, APPLICATION_ATTEMPT, CORRECT, OBSERVED);
        EvidenceEvent duplicateAttempt = new EvidenceEvent(id(2), TARGET.userId(), TARGET.topicId(), TARGET.subtopicId(),
                TARGET.conceptKey(), retrieval.studentAttemptId(), id(500), APPLICATION_ATTEMPT, CORRECT,
                null, null, OBSERVED, OBSERVED);

        rejects(input(List.of(), List.of(retrieval, duplicateId)), "duplicate evidence event ID");
        rejects(input(List.of(), List.of(retrieval, duplicateAttempt)), "duplicate evidence attempt association");
    }

    @Test
    void rejectsConflictingProjectionIdentitiesAndInconsistentSummaries() {
        EvidenceEvent event = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        LearningEvidence valid = projection(RETRIEVAL, EvidenceState.DEVELOPING, event);
        LearningEvidence sameKey = projection(TARGET, id(999), RETRIEVAL, EvidenceState.DEVELOPING, 1, OBSERVED);
        LearningEvidence sameId = projection(TARGET, valid.id(), APPLICATION, EvidenceState.INSUFFICIENT_EVIDENCE,
                0, null);
        List<LearningEvidence> inconsistent = List.of(
                projection(TARGET, id(999), RETRIEVAL, EvidenceState.STRONG, 1, OBSERVED),
                projection(TARGET, id(999), RETRIEVAL, EvidenceState.DEVELOPING, 2, OBSERVED),
                projection(TARGET, id(999), RETRIEVAL, EvidenceState.DEVELOPING, 1, OBSERVED.minusSeconds(1)));

        rejects(input(List.of(valid, sameKey), List.of(event)), "projection identities");
        rejects(input(List.of(valid, sameId), List.of(event)), "projection identities");
        for (LearningEvidence invalid : inconsistent) {
            rejects(input(List.of(invalid), List.of(event)), "evidence summary");
        }
        rejects(input(List.of(valid), List.of()), "evidence summary");
        rejects(input(List.of(), List.of(event)), "missing a projection");
    }

    @Test
    void rejectsFutureDatedEvidenceAndCompletionHistory() {
        EvidenceEvent future = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.plusNanos(1));
        rejects(input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, future)), List.of(future)), "future");

        EvidenceEvent event = event(2, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        HistoryEntry completed = history(1, Status.COMPLETED, OBSERVED, OBSERVED.plusNanos(1), event);
        rejects(input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, event)), List.of(event), completed),
                "completion");
    }

    @Test
    void rejectsCompletionBeforeEligibility() {
        EvidenceEvent event = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minus(3, DAYS));
        HistoryEntry completed = history(1, Status.COMPLETED, OBSERVED, OBSERVED.minusNanos(1), event);

        rejects(input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, event)), List.of(event), completed),
                "completion must not precede eligibility");
    }

    @Test
    void acceptsCompletionAtExactEligibilityAndEvaluationTime() {
        EvidenceEvent event = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED.minus(3, DAYS));
        HistoryEntry completed = history(1, Status.COMPLETED, OBSERVED, OBSERVED, event);
        Input input = input(List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, event)), List.of(event), completed);

        assertThat(decide(OBSERVED, input).eligibleAt()).isEqualTo(OBSERVED.plus(3, DAYS));
    }

    @Test
    void rejectsMissingAndMixedDimensionHistoryLinksAndCompetingOpenRecords() {
        EvidenceEvent retrieval = event(1, RETRIEVAL_ATTEMPT, CORRECT, OBSERVED);
        EvidenceEvent application = event(2, APPLICATION_ATTEMPT, CORRECT, OBSERVED);
        List<EvidenceEvent> events = List.of(retrieval, application);
        List<LearningEvidence> evidence = List.of(projection(RETRIEVAL, EvidenceState.DEVELOPING, retrieval),
                projection(APPLICATION, EvidenceState.DEVELOPING, application));
        HistoryEntry mixed = history(1, Status.CANCELLED, OBSERVED, null, retrieval, application);
        HistoryEntry missing = new HistoryEntry(id(301), TARGET, Status.COMPLETED, OBSERVED, OBSERVED,
                Set.of(id(999)));
        HistoryEntry pending = history(2, Status.PENDING, OBSERVED, null, application);
        HistoryEntry inProgress = history(3, Status.IN_PROGRESS, OBSERVED, null, retrieval);

        rejects(input(evidence, events, mixed), "one dimension");
        rejects(input(evidence, events, missing), "supplied evidence");
        rejects(input(evidence, events, pending, inProgress), "multiple open reviews");
    }

    private static void rejects(Input input, String message) {
        assertThatThrownBy(() -> policyAt(OBSERVED).evaluate(input)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(message);
    }

    private static Decision decide(Instant now, Input input) {
        return policyAt(now).evaluate(input).orElseThrow();
    }

    private static ReviewPolicy policyAt(Instant instant) {
        return new ReviewPolicy(Clock.fixed(instant, ZoneOffset.UTC));
    }

    private static Input input(List<LearningEvidence> projections, List<EvidenceEvent> events, HistoryEntry... history) {
        return new Input(TARGET, projections, events, List.of(history));
    }

    private static EvidenceEvent event(long number, EvidenceEventType type, EvidenceOutcome outcome, Instant at) {
        return event(TARGET, number, type, outcome, at);
    }

    private static EvidenceEvent event(
            Target target, long number, EvidenceEventType type, EvidenceOutcome outcome, Instant at) {
        String confidence = outcome == INCORRECT ? "HIGH" : "LOW";
        return new EvidenceEvent(id(number), target.userId(), target.topicId(), target.subtopicId(), target.conceptKey(),
                id(500 + number), id(600 + number), type, outcome, null, confidence, at, at);
    }

    private static LearningEvidence projection(EvidenceDimension dimension, EvidenceState state, EvidenceEvent... events) {
        Instant lastObservedAt = Stream.of(events).map(EvidenceEvent::occurredAt).max(Instant::compareTo).orElse(null);
        return projection(TARGET, id(200 + dimension.ordinal()), dimension, state, events.length, lastObservedAt);
    }

    private static LearningEvidence projection(
            Target target, UUID id, EvidenceDimension dimension, EvidenceState state, int count, Instant lastObservedAt) {
        return new LearningEvidence(id, new EvidenceProjectionKey(target.userId(), target.topicId(),
                target.subtopicId(), target.conceptKey(), dimension), state, count, lastObservedAt, OBSERVED);
    }

    private static HistoryEntry history(long number, Status status, Instant eligibleAt, Instant completedAt,
            EvidenceEvent... events) {
        Set<UUID> ids = Set.copyOf(Stream.of(events).map(EvidenceEvent::id).toList());
        return new HistoryEntry(id(300 + number), TARGET, status, eligibleAt, completedAt, ids);
    }

    private static UUID id(long number) {
        return new UUID(0, number);
    }
}
