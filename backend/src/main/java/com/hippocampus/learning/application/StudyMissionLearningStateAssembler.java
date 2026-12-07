package com.hippocampus.learning.application;

import com.hippocampus.learning.domain.LearningActivityType;
import com.hippocampus.learning.port.StudyMissionSourceCatalog;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import com.hippocampus.learning.domain.AttemptOutcome;
import com.hippocampus.learning.domain.RecordedAttemptOutcome;
import com.hippocampus.learning.domain.EvidenceDimension;
import com.hippocampus.learning.domain.EvidenceStrength;
import com.hippocampus.learning.domain.LearningActionConstraints;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivity;
import com.hippocampus.learning.domain.LearningActivityIntent;
import com.hippocampus.learning.domain.LearningEvidenceSnapshot;
import com.hippocampus.learning.domain.LearningObjective;
import com.hippocampus.learning.domain.LearningState;
import com.hippocampus.learning.domain.LearningTimeContext;
import com.hippocampus.learning.domain.MissionLifecycleState;
import com.hippocampus.learning.domain.RecentLearningActivity;
import com.hippocampus.learning.domain.SourceCapability;
import com.hippocampus.learning.domain.SourceReadiness;
import com.hippocampus.learning.domain.SourceRequirement;
import com.hippocampus.learning.domain.StudyMission;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.progress.domain.StudentAttempt;
import com.hippocampus.progress.port.LearningEvidenceReader;
import com.hippocampus.review.domain.ReviewRecord;
import com.hippocampus.review.port.ReviewRepository;

public class StudyMissionLearningStateAssembler {

    private final boolean deterministicPilot;
    private final StudyMissionSourceCatalog sources;
    private final ReviewRepository reviews;
    private final LearningEvidenceReader priorEvidence;

    public StudyMissionLearningStateAssembler() {
        this(false);
    }

    public StudyMissionLearningStateAssembler(boolean deterministicPilot) {
        this(deterministicPilot, null);
    }

    public StudyMissionLearningStateAssembler(boolean deterministicPilot, ReviewRepository reviews) {
        this(deterministicPilot, reviews, null);
    }

    public StudyMissionLearningStateAssembler(
            boolean deterministicPilot, ReviewRepository reviews, LearningEvidenceReader priorEvidence) {
        this(deterministicPilot, reviews, priorEvidence, null);
    }

    public StudyMissionLearningStateAssembler(boolean deterministicPilot, ReviewRepository reviews,
            LearningEvidenceReader priorEvidence, StudyMissionSourceCatalog sources) {
        this.sources = sources;
        this.deterministicPilot = deterministicPilot;
        this.reviews = reviews;
        this.priorEvidence = priorEvidence;
    }

    boolean connectionRelevantAtStart() {
        return deterministicPilot;
    }

    Map<EvidenceDimension, EvidenceStrength> historicalFor(StudyMission mission, LearningObjective objective) {
        if (priorEvidence == null || mission.reviewRecordId() != null) {
            return Map.of();
        }
        var strengths = new EnumMap<EvidenceDimension, EvidenceStrength>(EvidenceDimension.class);
        var historical = priorEvidence.findOwnedTarget(mission.userId(), mission.topicId(),
                mission.subtopicId(), conceptKey(objective));
        for (var projection : historical) {
            var dimension = switch (projection.projectionKey().dimension()) {
                case RETRIEVAL -> EvidenceDimension.RECALL;
                case UNDERSTANDING -> EvidenceDimension.UNDERSTANDING;
                case CONNECTION -> EvidenceDimension.CONNECTION;
                case APPLICATION -> EvidenceDimension.APPLICATION;
                case VISUAL_IDENTIFICATION -> EvidenceDimension.VISUAL_IDENTIFICATION;
                case REVIEW_RETENTION -> null;
            };
            if (dimension != null) {
                strengths.put(dimension, switch (projection.state()) {
                    case STRONG -> EvidenceStrength.STRONG;
                    case DEVELOPING -> EvidenceStrength.DEVELOPING;
                    case WEAK -> EvidenceStrength.WEAK;
                    case INSUFFICIENT_EVIDENCE -> EvidenceStrength.INSUFFICIENT;
                });
            }
        }
        return strengths;
    }

    public LearningState assembleForSubmission(
            StudyMission mission,
            LearningActivity current,
            Map<UUID, List<StudentAttempt>> attempts,
            AttemptOutcome pendingOutcome,
            Instant now) {
        Objects.requireNonNull(pendingOutcome, "pendingOutcome must not be null");
        return assemble(mission, current, attempts, pendingOutcome, now);
    }

    public LearningState assembleFromPersistedAttempts(
            StudyMission mission,
            LearningActivity current,
            Map<UUID, List<StudentAttempt>> attempts,
            Instant now) {
        return assemble(mission, current, attempts, null, now);
    }

    private LearningState assemble(
            StudyMission mission,
            LearningActivity current,
            Map<UUID, List<StudentAttempt>> attempts,
            AttemptOutcome pendingOutcome,
            Instant now) {
        Objects.requireNonNull(mission, "mission must not be null");
        Objects.requireNonNull(current, "current must not be null");
        Objects.requireNonNull(attempts, "attempts must not be null");
        Objects.requireNonNull(now, "now must not be null");

        Map<UUID, LearningObjective> objectivesById = new LinkedHashMap<>();
        for (LearningObjective objective : mission.objectives()) {
            objectivesById.put(objective.id(), objective);
        }
        LearningObjective currentObjective = objectiveFor(
                objectivesById, current, "The current activity has no valid learning objective.");
        EnumMap<EvidenceDimension, EvidenceStrength> evidence = new EnumMap<>(EvidenceDimension.class);
        List<RecentLearningActivity> recent = new ArrayList<>();
        mission.activities().stream()
                .sorted(Comparator.comparingInt(LearningActivity::sequenceNumber))
                .forEach(activity -> {
                    LearningObjective activityObjective = activity.id().equals(current.id())
                            ? currentObjective
                            : objectiveFor(
                                    objectivesById,
                                    activity,
                                    "A mission activity has no valid learning objective.");
                    List<StudentAttempt> activityAttempts = attempts.getOrDefault(activity.id(), List.of());
                    activityAttempts.stream()
                            .sorted(Comparator.comparingInt(StudentAttempt::attemptNumber))
                            .forEach(attempt -> addHistory(
                                    recent, evidence, mission, currentObjective, activityObjective,
                                    activity, outcome(attempt.evaluationStatus())));
                    if (activity.id().equals(current.id()) && pendingOutcome != null) {
                        addHistory(
                                recent, evidence, mission, currentObjective, activityObjective,
                                activity, RecordedAttemptOutcome.fromGrade(pendingOutcome));
                    }
                    if (activityAttempts.isEmpty()
                            && !(activity.id().equals(current.id()) && pendingOutcome != null)
                            && isDurablePresentationCompletion(activity)
                            && activity.difficulty() != null) {
                        recent.add(activity.toRecentLearningActivity(
                                conceptKey(activityObjective), mission.id(), null,
                                LearningActivityIntent.STANDARD,
                                activity.generatedArtifactId() != null));
                    }
                });
        int available = mission.availableTimeMinutes() == null ? 0 : mission.availableTimeMinutes();
        int age = mission.startedAt() == null ? 0
                : Math.max(0, Math.toIntExact(Math.min(Integer.MAX_VALUE,
                        Duration.between(mission.startedAt(), now).toMinutes())));
        int remaining = Math.max(0, available - age);
        LearningActionConstraints constraints = constraintsFor(mission.groundingMode());
        if (mission.reviewRecordId() != null) {
            constraints = constraints.withRepetitionIntent(LearningActivityIntent.SPACED_REVIEW);
        }
        EvidenceDimension assessment = reviewAssessment(mission);
        return new LearningState(
                mission.id(), currentObjective.id(), conceptKey(currentObjective), MissionLifecycleState.ACTIVE,
                mission.learningState(), new LearningEvidenceSnapshot(evidence, historicalFor(mission, currentObjective)),
                sourceCapability(mission), new LearningTimeContext(available, remaining, age),
                recent, deterministicPilot || assessment == EvidenceDimension.CONNECTION, constraints, assessment, currentObjective.visualIdentificationRequired());
    }

    private EvidenceDimension reviewAssessment(StudyMission mission) {
        if (mission.reviewRecordId() == null) {
            return null;
        }
        if (reviews == null) {
            throw new IllegalStateException("Review provenance is unavailable.");
        }
        return switch (reviews.findSupportingEventType(mission.userId(), mission.reviewRecordId(), mission.id())
                .orElseThrow(() -> new ActivityMaterializationException(
                        ActivityMaterializationException.Reason.STALE_MISSION, "Review provenance is unavailable."))) {
            case RETRIEVAL_ATTEMPT -> EvidenceDimension.RECALL;
            case VISUAL_IDENTIFICATION -> throw ReviewRecord.visualAssessmentUnsupported();
            case UNDERSTANDING_ATTEMPT -> EvidenceDimension.UNDERSTANDING;
            case CONNECTION_ATTEMPT -> EvidenceDimension.CONNECTION;
            case APPLICATION_ATTEMPT -> EvidenceDimension.APPLICATION;
        };
    }

    private static boolean isDurablePresentationCompletion(LearningActivity activity) {
        return "COMPLETED".equals(activity.status())
                && activity.completedAt() != null
                && (activity.representedActionType() == LearningActionType.UNDERSTAND
                        || activity.representedActionType() == LearningActionType.HINT
                        || activity.representedActionType() == LearningActionType.PREREQUISITE_SUPPORT
                        || activity.representedActionType() == LearningActionType.CONNECT);
    }

    private static LearningObjective objectiveFor(
            Map<UUID, LearningObjective> objectivesById,
            LearningActivity activity,
            String failureMessage) {
        LearningObjective objective = objectivesById.get(activity.learningObjectiveId());
        if (objective == null) {
            throw new ActivityResponseException(
                    ActivityResponseException.Reason.ACTIVITY_NOT_CURRENT, failureMessage);
        }
        return objective;
    }

    private static void addHistory(
            List<RecentLearningActivity> recent,
            Map<EvidenceDimension, EvidenceStrength> evidence,
            StudyMission mission,
            LearningObjective currentObjective,
            LearningObjective activityObjective,
            LearningActivity activity,
            RecordedAttemptOutcome outcome) {
        EvidenceDimension dimension = activity.activityType() == LearningActivityType.VISUAL
                && activity.representedActionType() == LearningActionType.RETRIEVE
                ? EvidenceDimension.VISUAL_IDENTIFICATION : dimensionFor(activity.representedActionType());
        if (activityObjective.id().equals(currentObjective.id()) && dimension != null) {
            EvidenceStrength strength = strengthFor(outcome);
            evidence.merge(dimension, strength, (left, right) -> left.compareTo(right) >= 0 ? left : right);
        }
        if (activity.difficulty() != null) {
            recent.add(activity.toRecentLearningActivity(
                    conceptKey(activityObjective), mission.id(), outcome,
                    LearningActivityIntent.STANDARD, activity.generatedArtifactId() != null));
        }
    }

    private static RecordedAttemptOutcome outcome(String status) {
        return RecordedAttemptOutcome.fromStored(status);
    }

    private static EvidenceStrength strengthFor(RecordedAttemptOutcome outcome) {
        return switch (outcome) {
            case CORRECT -> EvidenceStrength.DEVELOPING;
            case LEGACY_PARTIAL -> EvidenceStrength.WEAK;
            case INCORRECT -> EvidenceStrength.INSUFFICIENT;
        };
    }

    private static EvidenceDimension dimensionFor(LearningActionType actionType) {
        return switch (actionType) {
            case UNDERSTAND, HINT, PREREQUISITE_SUPPORT, UNDERSTANDING_CHECK -> EvidenceDimension.UNDERSTANDING;
            case RETRIEVE -> EvidenceDimension.RECALL;
            case CONNECT -> EvidenceDimension.CONNECTION;
            case APPLY -> EvidenceDimension.APPLICATION;
            default -> null;
        };
    }

    private SourceCapability sourceCapability(StudyMission mission) {
        if (sources != null) {
            return sources.resolveFrozen(mission).map(result -> StartStudyMissionUseCase.sourceCapability(result.sources()))
                    .orElseGet(() -> StartStudyMissionUseCase.sourceCapability(List.of()));
        }
        boolean available = !mission.materials().isEmpty();
        return new SourceCapability(
                available ? SourceReadiness.READY : SourceReadiness.INSUFFICIENT,
                available, false, false);
    }

    private static LearningActionConstraints constraintsFor(StudyMissionGroundingMode mode) {
        return switch (mode) {
            case STRICT_SOURCE -> new LearningActionConstraints(
                    SourceRequirement.REQUIRED, false, false, null, null,
                    LearningActivityIntent.STANDARD);
            case SOURCE_FIRST -> new LearningActionConstraints(
                    SourceRequirement.REQUIRED, false, true, null, null,
                    LearningActivityIntent.STANDARD);
            case GENERAL_KNOWLEDGE -> LearningActionConstraints.unconstrained();
        };
    }

    private static String conceptKey(LearningObjective objective) {
        return firstNonBlank(objective.conceptKey(), objective.objectiveText());
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second != null && !second.isBlank() ? second : null;
    }
}
