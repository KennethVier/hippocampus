package com.hippocampus.learning.domain;

import static com.hippocampus.learning.domain.LearningRationaleCodes.FEEDBACK_DUE;
import static com.hippocampus.learning.domain.LearningRationaleCodes.MISSION_PAUSED;
import static com.hippocampus.learning.domain.LearningRationaleCodes.MISSION_PLANNED;
import static com.hippocampus.learning.domain.LearningRationaleCodes.MISSION_TERMINAL;
import static com.hippocampus.learning.domain.LearningRationaleCodes.OBJECTIVE_COMPLETE;
import static com.hippocampus.learning.domain.LearningRationaleCodes.PREREQUISITE_SUPPORT;
import static com.hippocampus.learning.domain.LearningRationaleCodes.READY_FOR_RETRIEVAL;
import static com.hippocampus.learning.domain.LearningRationaleCodes.REFLECTION_DUE;
import static com.hippocampus.learning.domain.LearningRationaleCodes.RETRIEVAL_GAP;
import static com.hippocampus.learning.domain.LearningRationaleCodes.TIME_LIMIT;

import com.hippocampus.learning.domain.policy.AiRagFailurePolicy;
import com.hippocampus.learning.domain.policy.AntiRepetitionPolicy;
import com.hippocampus.learning.domain.policy.ApplicationPolicy;
import com.hippocampus.learning.domain.policy.ConnectionPolicy;
import com.hippocampus.learning.domain.policy.ScaffoldingPolicy;
import com.hippocampus.learning.domain.policy.SourceCapabilityPolicy;
import com.hippocampus.learning.domain.policy.TimeAwareMissionPolicy;
import com.hippocampus.learning.domain.policy.UnderstandRetrievePolicy;
import java.util.Objects;

public final class LearningEngine {

    private final UnderstandRetrievePolicy understandRetrievePolicy;
    private final ConnectionPolicy connectionPolicy;
    private final ApplicationPolicy applicationPolicy;
    private final ScaffoldingPolicy scaffoldingPolicy;
    private final SourceCapabilityPolicy sourceCapabilityPolicy;
    private final TimeAwareMissionPolicy timeAwareMissionPolicy;
    private final AntiRepetitionPolicy antiRepetitionPolicy;
    private final AiRagFailurePolicy aiRagFailurePolicy;

    public LearningEngine(LearningPolicyConfiguration configuration) {
        this(configuration, false);
    }

    public LearningEngine(LearningPolicyConfiguration configuration, boolean deterministicPilot) {
        Objects.requireNonNull(configuration, "configuration must not be null");
        this.understandRetrievePolicy = new UnderstandRetrievePolicy();
        this.connectionPolicy = new ConnectionPolicy();
        this.applicationPolicy = new ApplicationPolicy(configuration,
                deterministicPilot ? EvidenceStrength.DEVELOPING : EvidenceStrength.STRONG);
        this.scaffoldingPolicy = new ScaffoldingPolicy(configuration);
        this.sourceCapabilityPolicy = new SourceCapabilityPolicy();
        this.timeAwareMissionPolicy = new TimeAwareMissionPolicy(configuration);
        this.antiRepetitionPolicy = new AntiRepetitionPolicy(configuration);
        this.aiRagFailurePolicy = new AiRagFailurePolicy();
    }

    public NextLearningAction decide(LearningState state) {
        Objects.requireNonNull(state, "state must not be null");
        NextLearningAction lifecycleAction = lifecycleAction(state);
        if (lifecycleAction != null) {
            return lifecycleAction;
        }

        boolean review = state.actionConstraints().repetitionIntent() == LearningActivityIntent.SPACED_REVIEW;
        boolean closing = switch (state.currentStage()) {
            case FEEDBACK, REFLECTION, EVIDENCE_UPDATE -> true;
            default -> false;
        };
        NextLearningAction candidate = review && !closing ? reviewOpeningAction(state) : null;
        if (candidate == null) {
            candidate = progressionAction(state, review && closing);
            if ((!review || (!closing && candidate.actionType() != LearningActionType.UNDERSTANDING_CHECK))
                    && (candidate.actionType() == LearningActionType.APPLY
                            || state.currentStage() != LearningStage.APPLICATION)) {
                candidate = scaffoldingPolicy.select(state).orElse(candidate);
            }
        }
        NextLearningAction sourceSafe = sourceCapabilityPolicy.adjust(state, candidate);
        NextLearningAction timeSafe = timeAwareMissionPolicy.adjust(state, sourceSafe);
        if (review && (!closing || candidate.actionType() == LearningActionType.FEEDBACK)
                && TIME_LIMIT.equals(timeSafe.rationaleCode())
                && (timeSafe.actionType() == LearningActionType.REFLECT
                        || timeSafe.actionType() == LearningActionType.COMPLETE)) {
            return action(state, LearningActionType.PAUSE, null, TIME_LIMIT, false);
        }
        if (state.visualIdentificationRequired() && timeSafe.actionType() == LearningActionType.RETRIEVE) {
            var identification = new NextLearningAction(timeSafe.actionType(), timeSafe.learningObjectiveId(),
                    timeSafe.conceptKey(), timeSafe.difficulty(), timeSafe.rationaleCode(), true,
                    timeSafe.constraints().forVisualIdentification());
            timeSafe = sourceCapabilityPolicy.adjust(state, identification);
        }
        return antiRepetitionPolicy.adjust(state, timeSafe);
    }

    public NextLearningAction decideAfterClosurePresentation(LearningState state, LearningActionType completed) {
        LearningStage next = switch (completed) {
            case FEEDBACK -> LearningStage.REFLECTION;
            case REFLECT -> LearningStage.EVIDENCE_UPDATE;
            default -> throw new IllegalArgumentException("Expected a mission closure presentation");
        };
        return decide(new LearningState(state.missionId(), state.learningObjectiveId(), state.conceptKey(),
                state.missionState(), next, state.evidence(), state.sourceCapability(), state.timeContext(),
                state.recentActivityHistory(), state.connectionRelevant(), state.actionConstraints(), state.reviewAssessment(), state.visualIdentificationRequired()));
    }

    public NextLearningAction handleFailure(
            LearningState state,
            LearningDependencyFailure failure,
            NextLearningAction failedAction) {
        Objects.requireNonNull(state, "state must not be null");
        NextLearningAction lifecycleAction = lifecycleAction(state);
        if (lifecycleAction != null) {
            return lifecycleAction;
        }
        return sourceCapabilityPolicy.adjust(state, aiRagFailurePolicy.handle(state, failure, failedAction));
    }

    private static NextLearningAction reviewOpeningAction(LearningState state) {
        var history = state.recentActivityHistory();
        if (history.isEmpty() && state.currentStage() == LearningStage.RETRIEVAL) {
            return new NextLearningAction(LearningActionType.RETRIEVE, state.learningObjectiveId(), state.conceptKey(),
                    LearningDifficulty.FOUNDATIONAL, READY_FOR_RETRIEVAL, true,
                    state.actionConstraints().withRetrievalActivityType(RetrievalActivityType.SHORT_ANSWER));
        }
        if (history.size() == 1 && history.getFirst().activityType().equals(LearningActionType.RETRIEVE.name())) {
            return switch (history.getFirst().attemptOutcome()) {
                case CORRECT -> state.reviewAssessment() == EvidenceDimension.RECALL
                        ? action(state, LearningActionType.FEEDBACK, null, FEEDBACK_DUE, false) : null;
                case INCORRECT, LEGACY_PARTIAL -> action(
                        state, LearningActionType.UNDERSTAND, LearningDifficulty.FOUNDATIONAL, RETRIEVAL_GAP, true);
                case null -> null;
            };
        }
        return null;
    }

    private NextLearningAction progressionAction(LearningState state, boolean closingReview) {
        if (!closingReview && (!state.evidence().isAtLeast(EvidenceDimension.UNDERSTANDING, EvidenceStrength.DEVELOPING)
                || !state.evidence().isAtLeast(state.retrievalDimension(), EvidenceStrength.DEVELOPING))) {
            return understandRetrievePolicy.select(state);
        }
        if (!closingReview && (state.reviewAssessment() == EvidenceDimension.UNDERSTANDING
                || state.reviewAssessment() == EvidenceDimension.CONNECTION)
                && state.evidence().isAtLeast(state.reviewAssessment(), EvidenceStrength.DEVELOPING)) {
            return action(state, LearningActionType.FEEDBACK, null, FEEDBACK_DUE, false);
        }
        return switch (state.currentStage()) {
            case UNDERSTANDING, RETRIEVAL -> state.connectionRelevant()
                    ? connectionPolicy.select(state).orElseGet(() -> applicationPolicy.select(state))
                    : applicationPolicy.select(state);
            case CONNECTION -> connectionPolicy.select(state).orElseGet(() -> applicationPolicy.select(state));
            case APPLICATION -> applicationPolicy.select(state);
            case PREREQUISITE_SUPPORT -> action(
                    state,
                    LearningActionType.UNDERSTAND,
                    LearningDifficulty.FOUNDATIONAL,
                    PREREQUISITE_SUPPORT,
                    true);
            case FEEDBACK -> action(state, LearningActionType.FEEDBACK, null, FEEDBACK_DUE, false);
            case REFLECTION -> action(state, LearningActionType.REFLECT, null, REFLECTION_DUE, false);
            case EVIDENCE_UPDATE -> action(state, LearningActionType.COMPLETE, null, OBJECTIVE_COMPLETE, false);
        };
    }

    private static NextLearningAction lifecycleAction(LearningState state) {
        return switch (state.missionState()) {
            case PLANNED -> action(state, LearningActionType.START, null, MISSION_PLANNED, false);
            case PAUSED -> action(state, LearningActionType.RESUME, null, MISSION_PAUSED, false);
            case COMPLETED -> action(state, LearningActionType.COMPLETE, null, MISSION_TERMINAL, false);
            case STOPPED -> action(state, LearningActionType.STOP, null, MISSION_TERMINAL, false);
            case ACTIVE -> null;
        };
    }

    private static NextLearningAction action(
            LearningState state,
            LearningActionType actionType,
            LearningDifficulty difficulty,
            String rationale,
            boolean aiTaskRequired) {
        return new NextLearningAction(
                actionType,
                state.learningObjectiveId(),
                state.conceptKey(),
                difficulty,
                rationale,
                aiTaskRequired,
                state.actionConstraints()
                        .withoutRetrievalActivityType()
                        .withoutApplicationActivityLevel());
    }
}
