package com.hippocampus.learning.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.hippocampus.learning.domain.AttemptOutcome;
import com.hippocampus.learning.domain.EvidenceDimension;
import com.hippocampus.learning.domain.EvidenceStrength;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivity;
import com.hippocampus.learning.domain.LearningActivityType;
import com.hippocampus.learning.domain.LearningDifficulty;
import com.hippocampus.learning.domain.LearningObjective;
import com.hippocampus.learning.domain.LearningObjectiveStatus;
import com.hippocampus.learning.domain.LearningStage;
import com.hippocampus.learning.domain.StudyMission;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.learning.domain.StudyMissionStatus;
import com.hippocampus.learning.domain.policy.UnderstandRetrievePolicy;

class StudyMissionLearningStateAssemblerTests {

    private static final Instant NOW = Instant.parse("2026-10-03T08:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID MISSION_ID = UUID.randomUUID();
    private static final UUID OBJECTIVE_ID = UUID.randomUUID();

    private final StudyMissionLearningStateAssembler assembler =
            new StudyMissionLearningStateAssembler();

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.CsvSource({"INCORRECT,CORRECT,FEEDBACK", "CORRECT,INCORRECT,RETRY"})
    void latestApplyOutcomeControlsPilotProgression(String previous, AttemptOutcome latest,
            LearningActionType expected) {
        var apply = activity(LearningActionType.APPLY, 4);
        var check = activity(LearningActionType.UNDERSTANDING_CHECK, 1);
        var retrieve = activity(LearningActionType.RETRIEVE, 2);
        var connect = activity(LearningActionType.CONNECT, 3);
        var original = mission(apply);
        var mission = new StudyMission(original.id(), original.userId(), original.topicId(),
                original.subtopicId(), original.status(), LearningStage.APPLICATION,
                StudyMissionGroundingMode.GENERAL_KNOWLEDGE, original.availableTimeMinutes(), original.startedAt(),
                null, null, apply.id(), original.materials(), original.objectives(),
                List.of(apply, check, retrieve, connect), original.createdAt(), original.updatedAt());
        var attempts = Map.of(apply.id(), List.of(historical(apply, previous)),
                check.id(), List.of(historical(check, "CORRECT")),
                retrieve.id(), List.of(historical(retrieve, "CORRECT")),
                connect.id(), List.of(historical(connect, "CORRECT")));
        var state = new StudyMissionLearningStateAssembler(true)
                .assembleForSubmission(mission, apply, attempts, latest, NOW);
        var durations = new java.util.EnumMap<LearningActionType, Integer>(LearningActionType.class);
        for (var action : LearningActionType.values()) {
            durations.put(action, 2);
        }
        var engine = new com.hippocampus.learning.domain.LearningEngine(
                new com.hippocampus.learning.domain.LearningPolicyConfiguration(2, 3, 4, 5, 2, 3, durations), true);

        assertThat(state.recentActivityHistory().getLast().attemptOutcome().name()).isEqualTo(latest.name());
        assertThat(state.evidence().strengthOf(EvidenceDimension.APPLICATION)).isEqualTo(EvidenceStrength.DEVELOPING);
        assertThat(engine.decide(state).actionType()).isEqualTo(expected);
    }

    @Test
    void correctUnderstandingCheckContributesDevelopingUnderstandingAndNoRecall() {
        LearningActivity check = activity(LearningActionType.UNDERSTANDING_CHECK);

        var state = assembler.assembleForSubmission(
                mission(check), check, Map.of(check.id(), List.of()), AttemptOutcome.CORRECT, NOW);

        assertThat(state.evidence().strengthOf(EvidenceDimension.UNDERSTANDING))
                .isEqualTo(EvidenceStrength.DEVELOPING);
        assertThat(state.evidence().strengthOf(EvidenceDimension.RECALL))
                .isEqualTo(EvidenceStrength.INSUFFICIENT);
        assertThat(new UnderstandRetrievePolicy().select(state).actionType())
                .isEqualTo(LearningActionType.RETRIEVE);
    }

    @Test
    void incorrectUnderstandingCheckDoesNotAdvanceToRetrieval() {
        LearningActivity check = activity(LearningActionType.UNDERSTANDING_CHECK);
        var state = assembler.assembleForSubmission(
                mission(check), check, Map.of(), AttemptOutcome.INCORRECT, NOW);
        assertThat(state.evidence().strengthOf(EvidenceDimension.UNDERSTANDING))
                .isEqualTo(EvidenceStrength.INSUFFICIENT);
        assertThat(new UnderstandRetrievePolicy().select(state).actionType()).isEqualTo(LearningActionType.UNDERSTAND);
    }

    @Test
    void historicalPartialRetainsWeakEvidenceAndUnsuccessfulBehaviorWithoutRegrading() {
        LearningActivity check = activity(LearningActionType.UNDERSTANDING_CHECK);
        var attempt = historical(check, "PARTIAL");
        var state = assembler.assembleFromPersistedAttempts(mission(check), check,
                Map.of(check.id(), List.of(attempt)), NOW);
        assertThat(attempt.evaluationStatus()).isEqualTo("PARTIAL");
        assertThat(state.evidence().strengthOf(EvidenceDimension.UNDERSTANDING)).isEqualTo(EvidenceStrength.WEAK);
        assertThat(state.recentActivityHistory().getFirst().isUnsuccessfulAttempt()).isTrue();
        assertThat(state.recentActivityHistory().getFirst().attemptOutcome())
                .isEqualTo(com.hippocampus.learning.domain.RecordedAttemptOutcome.LEGACY_PARTIAL);
        assertThat(new UnderstandRetrievePolicy().select(state).actionType()).isEqualTo(LearningActionType.UNDERSTAND);
    }

    @Test
    void unknownHistoryFailsInsteadOfBecomingIncorrect() {
        LearningActivity check = activity(LearningActionType.UNDERSTANDING_CHECK);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> assembler.assembleFromPersistedAttempts(
                mission(check), check, Map.of(check.id(), List.of(historical(check, "UNKNOWN"))), NOW))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("Unknown historical");
    }

    private static com.hippocampus.progress.domain.StudentAttempt historical(LearningActivity check, String status) {
        return new com.hippocampus.progress.domain.StudentAttempt(
                UUID.randomUUID(), USER_ID, check.id(), 1, "Historical response", null, NOW, status, null, null, NOW);
    }

    @Test
    void normalRetrieveStillContributesRecallOnly() {
        LearningActivity retrieve = activity(LearningActionType.RETRIEVE);

        var state = assembler.assembleForSubmission(
                mission(retrieve), retrieve, Map.of(retrieve.id(), List.of()), AttemptOutcome.CORRECT, NOW);

        assertThat(state.evidence().strengthOf(EvidenceDimension.RECALL))
                .isEqualTo(EvidenceStrength.DEVELOPING);
        assertThat(state.evidence().strengthOf(EvidenceDimension.UNDERSTANDING))
                .isEqualTo(EvidenceStrength.INSUFFICIENT);
    }

    @Test
    void validatedConnectAttemptContributesConnectionEvidenceOnly() {
        LearningActivity connect = activity(LearningActionType.CONNECT);

        var state = assembler.assembleForSubmission(
                mission(connect), connect, Map.of(connect.id(), List.of()), AttemptOutcome.CORRECT, NOW);

        assertThat(state.evidence().strengthOf(EvidenceDimension.CONNECTION))
                .isEqualTo(EvidenceStrength.DEVELOPING);
        assertThat(state.evidence().strengthOf(EvidenceDimension.RECALL))
                .isEqualTo(EvidenceStrength.INSUFFICIENT);
    }

    private static LearningActivity activity(LearningActionType representedAction) {
        return activity(representedAction, 1);
    }

    private static LearningActivity activity(LearningActionType representedAction, int sequence) {
        LearningActivityType activityType = representedAction == LearningActionType.CONNECT
                ? LearningActivityType.CONNECT
                : LearningActivityType.RETRIEVE;
        return new LearningActivity(
                UUID.randomUUID(), OBJECTIVE_ID, activityType,
                representedAction, null, null, "PENDING", LearningDifficulty.FOUNDATIONAL,
                sequence, UUID.randomUUID(), true, NOW.minusSeconds(30), null,
                NOW.minusSeconds(60), Set.of());
    }

    private static StudyMission mission(LearningActivity activity) {
        return new StudyMission(
                MISSION_ID, USER_ID, UUID.randomUUID(), null, StudyMissionStatus.ACTIVE,
                LearningStage.UNDERSTANDING, StudyMissionGroundingMode.STRICT_SOURCE, 30,
                NOW.minusSeconds(300), null, null, activity.id(), List.of(),
                List.of(new LearningObjective(
                        OBJECTIVE_ID, "Explain cardiac output", "cardiac-output", "Cardiac output",
                        1, LearningObjectiveStatus.ACTIVE, NOW.minusSeconds(300))),
                List.of(activity), NOW.minusSeconds(300), NOW.minusSeconds(30));
    }
}
