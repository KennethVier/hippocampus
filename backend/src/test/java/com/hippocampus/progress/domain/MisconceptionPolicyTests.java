package com.hippocampus.progress.domain;

import static com.hippocampus.progress.domain.EvidenceOutcome.CORRECT;
import static com.hippocampus.progress.domain.EvidenceOutcome.INCORRECT;
import static com.hippocampus.progress.domain.EvidenceOutcome.PARTIAL;
import static com.hippocampus.progress.domain.MisconceptionPolicy.ObservationKind.AMBIGUOUS_CANDIDATE;
import static com.hippocampus.progress.domain.MisconceptionPolicy.ObservationKind.CORROBORATING_ERROR;
import static com.hippocampus.progress.domain.MisconceptionPolicy.ObservationKind.TARGETED_CORRECTIVE_SUCCESS;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.hippocampus.progress.domain.MisconceptionPolicy.Association;
import com.hippocampus.progress.domain.MisconceptionPolicy.Candidate;
import com.hippocampus.progress.domain.MisconceptionPolicy.Decision;
import com.hippocampus.progress.domain.MisconceptionPolicy.ObservationKind;
import com.hippocampus.progress.domain.MisconceptionPolicy.Rationale;
import com.hippocampus.progress.domain.MisconceptionPolicy.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

class MisconceptionPolicyTests {
    private static final Instant START = Instant.parse("2026-11-30T00:00:00Z");
    private static final Candidate CANDIDATE = new Candidate(id(1), id(2), id(3));
    private static final EvidenceEvent FIRST_ERROR = event(1, INCORRECT);
    private static final EvidenceEvent SECOND_ERROR = event(2, INCORRECT);
    private static final EvidenceEvent FIRST_SUCCESS = event(3, CORRECT);
    private static final EvidenceEvent SECOND_SUCCESS = event(4, CORRECT);
    private static final Association FIRST_ERROR_LINK = link(FIRST_ERROR, CORROBORATING_ERROR);
    private static final Association SECOND_ERROR_LINK = link(SECOND_ERROR, CORROBORATING_ERROR);
    private static final Association FIRST_SUCCESS_LINK = link(FIRST_SUCCESS, TARGETED_CORRECTIVE_SUCCESS);
    private static final Association SECOND_SUCCESS_LINK = link(SECOND_SUCCESS, TARGETED_CORRECTIVE_SUCCESS);

    private final MisconceptionPolicy policy = new MisconceptionPolicy();

    @ParameterizedTest
    @EnumSource(value = ObservationKind.class, names = {"AMBIGUOUS_CANDIDATE", "CORROBORATING_ERROR"})
    void singleCandidateObservationEstablishesPossible(ObservationKind kind) {
        Decision decision = evaluate(List.of(FIRST_ERROR), link(FIRST_ERROR, kind));

        assertDecision(decision, Status.POSSIBLE, Rationale.CANDIDATE_OBSERVED);
        assertEquals(List.of(FIRST_ERROR), decision.supportingEvents());
    }

    @Test
    void ambiguousEvidenceDoesNotCorroborateAnError() {
        EvidenceEvent thirdError = event(3, INCORRECT);
        Decision decision = evaluate(List.of(FIRST_ERROR, SECOND_ERROR, thirdError),
                link(FIRST_ERROR, AMBIGUOUS_CANDIDATE), link(SECOND_ERROR, AMBIGUOUS_CANDIDATE),
                link(thirdError, CORROBORATING_ERROR));

        assertDecision(decision, Status.POSSIBLE, Rationale.POSSIBLE_UNCHANGED);
    }

    @Test
    void twoIndependentErrorsPromoteTheCandidate() {
        assertDecision(evaluate(List.of(FIRST_ERROR, SECOND_ERROR), FIRST_ERROR_LINK, SECOND_ERROR_LINK),
                Status.ACTIVE, Rationale.CORROBORATING_ERRORS);
    }

    @Test
    void unlinkedErrorWithTheSameConceptKeyDoesNotPromote() {
        Decision decision = evaluate(List.of(FIRST_ERROR, SECOND_ERROR), FIRST_ERROR_LINK);

        assertDecision(decision, Status.POSSIBLE, Rationale.CANDIDATE_OBSERVED);
        assertEquals(List.of(FIRST_ERROR), decision.supportingEvents());
    }

    @Test
    void rejectsDuplicateEventsAndAssociations() {
        assertThrows(IllegalArgumentException.class,
                () -> evaluate(List.of(FIRST_ERROR, FIRST_ERROR), FIRST_ERROR_LINK));
        assertThrows(IllegalArgumentException.class,
                () -> evaluate(List.of(FIRST_ERROR), FIRST_ERROR_LINK, FIRST_ERROR_LINK));
    }

    @Test
    void rejectsMultipleAssociatedEventsFromTheSameAttempt() {
        EvidenceEvent duplicateAttempt = event(2, 1, 2, 2, INCORRECT, CANDIDATE.userId(), CANDIDATE.topicId());

        assertThrows(IllegalArgumentException.class, () -> evaluate(List.of(FIRST_ERROR, duplicateAttempt),
                FIRST_ERROR_LINK, link(duplicateAttempt, CORROBORATING_ERROR)));
    }

    @Test
    void repeatedSubmissionsOfAnActivityCountOnlyOnceForPromotion() {
        EvidenceEvent retry = event(2, 2, 1, 2, INCORRECT, CANDIDATE.userId(), CANDIDATE.topicId());

        assertDecision(evaluate(List.of(FIRST_ERROR, retry), FIRST_ERROR_LINK, link(retry, CORROBORATING_ERROR)),
                Status.POSSIBLE, Rationale.POSSIBLE_UNCHANGED);
    }

    @ParameterizedTest
    @MethodSource("conflictingEvidence")
    void rejectsConflictingEvidence(EvidenceEvent event, Association association) {
        assertThrows(IllegalArgumentException.class, () -> evaluate(List.of(event), association));
    }

    private static Stream<Arguments> conflictingEvidence() {
        return Stream.of(
                Arguments.of(event(1, 1, 1, 1, INCORRECT, id(99), CANDIDATE.topicId()), FIRST_ERROR_LINK),
                Arguments.of(event(1, 1, 1, 1, INCORRECT, CANDIDATE.userId(), id(99)), FIRST_ERROR_LINK),
                Arguments.of(FIRST_ERROR, new Association(FIRST_ERROR.id(), id(99), CORROBORATING_ERROR)),
                Arguments.of(FIRST_ERROR, SECOND_ERROR_LINK),
                Arguments.of(FIRST_ERROR, link(FIRST_ERROR, TARGETED_CORRECTIVE_SUCCESS)),
                Arguments.of(FIRST_SUCCESS, link(FIRST_SUCCESS, CORROBORATING_ERROR)),
                Arguments.of(event(1, PARTIAL), FIRST_ERROR_LINK));
    }

    @Test
    void oneTargetedSuccessLeavesMisconceptionActive() {
        assertDecision(evaluate(List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS),
                FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK),
                Status.ACTIVE, Rationale.ACTIVE_UNCHANGED);
    }

    @Test
    void repeatedSubmissionsOfACorrectiveActivityCountOnlyOnce() {
        EvidenceEvent retry = event(4, 4, 3, 4, CORRECT, CANDIDATE.userId(), CANDIDATE.topicId());

        assertDecision(evaluate(List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, retry),
                FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK, link(retry, TARGETED_CORRECTIVE_SUCCESS)),
                Status.ACTIVE, Rationale.ACTIVE_UNCHANGED);
    }

    @Test
    void twoTargetedSuccessesResolveAndPreserveSupportingHistory() {
        List<EvidenceEvent> history = List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, SECOND_SUCCESS);
        Decision decision = evaluate(history, FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK,
                SECOND_SUCCESS_LINK);

        assertDecision(decision, Status.RESOLVED, Rationale.TARGETED_CORRECTIONS);
        assertEquals(history, decision.supportingEvents());
        assertEquals(Optional.of(SECOND_SUCCESS.occurredAt()), decision.resolvedAt());
        assertThrows(UnsupportedOperationException.class, () -> decision.supportingEvents().clear());
    }

    @Test
    void laterErrorResetsCorrectionsEvenWhenItRepeatsAnErrorActivity() {
        EvidenceEvent laterError = event(5, 5, 1, 4, INCORRECT, CANDIDATE.userId(), CANDIDATE.topicId());
        EvidenceEvent nextSuccess = event(6, CORRECT);
        Association laterErrorLink = link(laterError, CORROBORATING_ERROR);
        Association nextSuccessLink = link(nextSuccess, TARGETED_CORRECTIVE_SUCCESS);

        Decision interrupted = evaluate(List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, laterError, nextSuccess),
                FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK, laterErrorLink, nextSuccessLink);
        assertDecision(interrupted, Status.ACTIVE, Rationale.ACTIVE_UNCHANGED);

        EvidenceEvent finalSuccess = event(7, CORRECT);
        Decision resolved = evaluate(
                List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, laterError, nextSuccess, finalSuccess),
                FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK, laterErrorLink, nextSuccessLink,
                link(finalSuccess, TARGETED_CORRECTIVE_SUCCESS));
        assertDecision(resolved, Status.RESOLVED, Rationale.TARGETED_CORRECTIONS);
        assertEquals(Optional.of(finalSuccess.occurredAt()), resolved.resolvedAt());
    }

    @Test
    void successesBeforeOrAtTheLatestErrorDoNotCount() {
        EvidenceEvent earlySuccess = event(6, 6, 6, 0, CORRECT, CANDIDATE.userId(), CANDIDATE.topicId());
        EvidenceEvent tiedSuccess = event(7, 7, 7, 2, CORRECT, CANDIDATE.userId(), CANDIDATE.topicId());

        assertDecision(evaluate(List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, earlySuccess, tiedSuccess),
                FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK,
                link(earlySuccess, TARGETED_CORRECTIVE_SUCCESS), link(tiedSuccess, TARGETED_CORRECTIVE_SUCCESS)),
                Status.ACTIVE, Rationale.ACTIVE_UNCHANGED);
    }

    @Test
    void unrelatedCorrectAnswersDoNotResolve() {
        Decision decision = evaluate(List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, SECOND_SUCCESS),
                FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK);

        assertDecision(decision, Status.ACTIVE, Rationale.ACTIVE_UNCHANGED);
        assertEquals(List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS), decision.supportingEvents());
    }

    @Test
    void ordinaryGradesHistoricalPartialAndConfidenceAloneHaveNoEffect() {
        EvidenceEvent historicalPartial = event(5, PARTIAL);
        List<EvidenceEvent> ordinaryEvents = List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, historicalPartial);
        Decision decision = evaluate(ordinaryEvents);

        assertTrue(decision.status().isEmpty());
        assertTrue(decision.supportingEvents().isEmpty());
        assertEquals(Rationale.NO_CANDIDATE_OBSERVATION, decision.rationale());
        assertEquals(evaluate(List.of(FIRST_ERROR, SECOND_ERROR), FIRST_ERROR_LINK, SECOND_ERROR_LINK),
                evaluate(ordinaryEvents, FIRST_ERROR_LINK, SECOND_ERROR_LINK));
    }

    @Test
    void reorderingEventsAndAssociationsPreservesTheDecisionAndLaterErrorsDoNotReopen() {
        List<EvidenceEvent> history = List.of(FIRST_ERROR, SECOND_ERROR, FIRST_SUCCESS, SECOND_SUCCESS);
        Decision resolved = evaluate(history, FIRST_ERROR_LINK, SECOND_ERROR_LINK, FIRST_SUCCESS_LINK,
                SECOND_SUCCESS_LINK);
        EvidenceEvent laterError = event(5, INCORRECT);

        assertEquals(resolved, evaluate(history.reversed(), SECOND_SUCCESS_LINK, FIRST_SUCCESS_LINK,
                SECOND_ERROR_LINK, FIRST_ERROR_LINK));
        assertEquals(resolved, evaluate(List.of(laterError, SECOND_SUCCESS, SECOND_ERROR, FIRST_SUCCESS, FIRST_ERROR),
                FIRST_ERROR_LINK, link(laterError, CORROBORATING_ERROR), SECOND_SUCCESS_LINK, SECOND_ERROR_LINK,
                FIRST_SUCCESS_LINK));
    }

    private Decision evaluate(List<EvidenceEvent> events, Association... associations) {
        return policy.evaluate(CANDIDATE, events, List.of(associations));
    }

    private static void assertDecision(Decision decision, Status status, Rationale rationale) {
        assertEquals(Optional.of(status), decision.status());
        assertEquals(rationale, decision.rationale());
    }

    private static Association link(EvidenceEvent event, ObservationKind kind) {
        return new Association(event.id(), CANDIDATE.id(), kind);
    }

    private static EvidenceEvent event(long sequence, EvidenceOutcome outcome) {
        return event(sequence, sequence, sequence, sequence, outcome, CANDIDATE.userId(), CANDIDATE.topicId());
    }

    private static EvidenceEvent event(
            long eventId, long attemptId, long activityId, long seconds, EvidenceOutcome outcome,
            UUID userId, UUID topicId) {
        Instant occurredAt = START.plusSeconds(seconds);
        return new EvidenceEvent(id(eventId), userId, topicId, null, "shared-concept", id(attemptId), id(activityId),
                EvidenceEventType.UNDERSTANDING_ATTEMPT, outcome, null, "HIGH", occurredAt, occurredAt);
    }

    private static UUID id(long value) {
        return new UUID(0, value);
    }
}
