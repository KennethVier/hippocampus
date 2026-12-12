package com.hippocampus.learning.application;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import org.springframework.transaction.annotation.Transactional;

import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.learning.domain.LearningActionConstraints;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivityIntent;
import com.hippocampus.learning.domain.LearningEngine;
import com.hippocampus.learning.domain.LearningEvidenceSnapshot;
import com.hippocampus.learning.domain.LearningObjective;
import com.hippocampus.learning.domain.LearningObjectiveStatus;
import com.hippocampus.learning.domain.LearningStage;
import com.hippocampus.learning.domain.LearningState;
import com.hippocampus.learning.domain.LearningTimeContext;
import com.hippocampus.learning.domain.MissionLifecycleState;
import com.hippocampus.learning.domain.MissionMaterial;
import com.hippocampus.learning.domain.NextLearningAction;
import com.hippocampus.learning.domain.SourceCapability;
import com.hippocampus.learning.domain.SourceReadiness;
import com.hippocampus.learning.domain.SourceRequirement;
import com.hippocampus.learning.domain.StudyMission;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.learning.domain.StudyMissionStatus;
import com.hippocampus.learning.domain.Subtopic;
import com.hippocampus.learning.domain.SubtopicStatus;
import com.hippocampus.learning.domain.Topic;
import com.hippocampus.learning.domain.TopicStatus;
import com.hippocampus.learning.port.StudyMissionRepository;
import com.hippocampus.learning.port.StudyMissionSourceCatalog;
import com.hippocampus.learning.port.SubtopicRepository;
import com.hippocampus.learning.port.TopicRepository;
import com.hippocampus.review.domain.ReviewRecord;
import com.hippocampus.shared.application.error.ApplicationNotFoundException;
import com.hippocampus.shared.domain.error.ErrorCode;

public class StartStudyMissionUseCase {

    private static final int REVIEW_MINUTES = 30;
    private static final ErrorCode SOURCE_NOT_FOUND =
            new ErrorCode("STUDY_MISSION_SOURCE_NOT_FOUND");

    private final CurrentUser currentUser;
    private final TopicRepository topics;
    private final SubtopicRepository subtopics;
    private final StudyMissionSourceCatalog sourceCatalog;
    private final StudyMissionRepository missions;
    private final LearningEngine learningEngine;
    private final Clock clock;
    private final StudyMissionLearningStateAssembler learningState;

    public StartStudyMissionUseCase(
            CurrentUser currentUser,
            TopicRepository topics,
            SubtopicRepository subtopics,
            StudyMissionSourceCatalog sourceCatalog,
            StudyMissionRepository missions,
            LearningEngine learningEngine,
            Clock clock) {
        this(currentUser, topics, subtopics, sourceCatalog, missions, learningEngine, clock,
                new StudyMissionLearningStateAssembler());
    }

    public StartStudyMissionUseCase(
            CurrentUser currentUser,
            TopicRepository topics,
            SubtopicRepository subtopics,
            StudyMissionSourceCatalog sourceCatalog,
            StudyMissionRepository missions,
            LearningEngine learningEngine,
            Clock clock,
            StudyMissionLearningStateAssembler learningState) {
        this.currentUser = Objects.requireNonNull(currentUser, "currentUser must not be null");
        this.topics = Objects.requireNonNull(topics, "topics must not be null");
        this.subtopics = Objects.requireNonNull(subtopics, "subtopics must not be null");
        this.sourceCatalog = Objects.requireNonNull(sourceCatalog, "sourceCatalog must not be null");
        this.missions = Objects.requireNonNull(missions, "missions must not be null");
        this.learningEngine = Objects.requireNonNull(learningEngine, "learningEngine must not be null");
        this.clock = Objects.requireNonNull(clock, "clock must not be null");
        this.learningState = Objects.requireNonNull(learningState, "learningState must not be null");
    }

    @Transactional
    public Result execute(Command command) {
        Objects.requireNonNull(command, "command must not be null");
        UUID ownerId = currentUser.authenticatedUser().userId();
        Topic topic = topics.findOwnedByIdWithActiveSubject(command.topicId(), ownerId)
                .filter(candidate -> candidate.status() == TopicStatus.ACTIVE)
                .orElseThrow(TopicFailures::notFound);
        Subtopic subtopic = resolveSubtopic(command.subtopicId(), command.topicId(), ownerId);

        List<StudyMissionSourceCatalog.SourceSelection> selections = command.sourceScopes().stream()
                .map(scope -> new StudyMissionSourceCatalog.SourceSelection(
                        scope.materialId(), scope.documentNodeId()))
                .toList();
        StudyMissionSourceCatalog.Resolution sourceResolution = sourceCatalog
                .resolve(ownerId, command.topicId(), selections)
                .orElseThrow(StartStudyMissionUseCase::sourceNotFound);

        String conceptKey = subtopic == null
                ? "topic:" + topic.id()
                : "subtopic:" + subtopic.id();
        String displayName = subtopic == null ? topic.name() : subtopic.name();
        if (command.visualIdentificationRequired()) {
            displayName = command.identificationTarget();
            conceptKey = LearningObjective.visualConceptKey(displayName);
        }
        return create(ownerId, command, conceptKey, displayName, sourceResolution, null);
    }

    boolean matchesLaunch(UUID owner, UUID id, UUID topic, String objective, int minutes,
                          UUID material, UUID version, UUID node) {
        var existing = missions.findOwnedByIdForUpdate(id, owner).orElseThrow(TopicFailures::notFound);
        if (!existing.topicId().equals(topic) || existing.subtopicId() != null || existing.reviewRecordId() != null
                || (existing.status() != StudyMissionStatus.ACTIVE && existing.status() != StudyMissionStatus.PAUSED)
                || existing.groundingMode() != StudyMissionGroundingMode.STRICT_SOURCE
                || !Objects.equals(existing.availableTimeMinutes(), minutes) || existing.objectives().size() != 1
                || existing.objectives().getFirst().visualIdentificationRequired()
                || !existing.objectives().getFirst().objectiveText().equals(objective)
                || existing.materials().size() != 1) return false;
        var scope = existing.materials().getFirst();
        if (!scope.materialId().equals(material) || !scope.materialVersionId().equals(version)
                || !Objects.equals(scope.documentNodeId(), node)) return false;
        return sourceCatalog.resolveFrozen(existing).isPresent();
    }

    Result startReview(ReviewRecord review) {
        UUID ownerId = currentUser.authenticatedUser().userId();
        var target = review.target();
        if (!ownerId.equals(target.userId())) {
            throw TopicFailures.notFound();
        }
        var sources = sourceCatalog.resolveForTopic(ownerId, target.topicId());
        if (sources.sources().isEmpty()) {
            throw sourceNotFound();
        }
        String scopeName = target.subtopicId() == null ? review.topicName() : review.subtopicName();
        String conceptKey = target.conceptKey();
        String scopeKey = target.subtopicId() == null ? "topic:" + target.topicId() : "subtopic:" + target.subtopicId();
        String label = conceptKey == null || conceptKey.equals(scopeKey) ? scopeName : conceptKey;
        var command = new Command(target.topicId(), target.subtopicId(), "Review " + label, REVIEW_MINUTES,
                StudyMissionGroundingMode.STRICT_SOURCE, List.of());
        return create(ownerId, command, conceptKey, label, sources, review.id());
    }

    @Transactional
    public UUID createMission(UUID topicId, UUID subtopicId, String objective, int minutes, String mode,
            List<SelectedSourceScope> scopes, boolean visualIdentificationRequired, String identificationTarget) {
        StudyMissionGroundingMode groundingMode;
        try {
            groundingMode = StudyMissionGroundingMode.valueOf(mode);
        } catch (IllegalArgumentException invalidMode) {
            throw new StartStudyMissionValidationException("Unsupported grounding mode");
        }
        return execute(new Command(topicId, subtopicId, objective, minutes, groundingMode, scopes,
                visualIdentificationRequired, identificationTarget)).mission().id();
    }

    public void prepareOpening(UUID missionId, MaterializeLearningActivityUseCase materialize) {
        var mission = missions.findOwnedById(missionId, currentUser.authenticatedUser().userId())
                .filter(candidate -> candidate.reviewRecordId() == null && candidate.status() == StudyMissionStatus.ACTIVE)
                .orElseThrow(StartStudyMissionUseCase::sourceNotFound);
        if (mission.currentActivityId() != null) return;
        var resolution = sourceCatalog.resolveFrozen(mission).orElseThrow(StartStudyMissionUseCase::sourceNotFound);
        materialize.executeOpening(new MaterializeLearningActivityUseCase.Command(mission.id(),
                firstAction(mission, sourceCapability(resolution.sources()))));
    }

    NextLearningAction initialReviewAction(StudyMission mission) {
        var selections = mission.materials().stream()
                .map(material -> new StudyMissionSourceCatalog.SourceSelection(material.materialId(), material.documentNodeId()))
                .toList();
        var resolution = sourceCatalog.resolve(mission.userId(), mission.topicId(), selections)
                .filter(resolved -> resolved.sources().size() == mission.materials().size()
                        && resolved.sources().stream().allMatch(source -> mission.materials().stream().anyMatch(material ->
                                material.materialId().equals(source.materialId())
                                        && material.materialVersionId().equals(source.materialVersionId())
                                        && Objects.equals(material.documentNodeId(), source.documentNodeId()))))
                .orElseThrow(StartStudyMissionUseCase::sourceNotFound);
        var action = firstAction(mission, sourceCapability(resolution.sources()));
        if (action.actionType() != LearningActionType.RETRIEVE) {
            throw sourceNotFound();
        }
        return action;
    }

    private Result create(UUID ownerId, Command command, String conceptKey, String displayName,
            StudyMissionSourceCatalog.Resolution sourceResolution, UUID reviewId) {
        Instant now = clock.instant();
        LearningObjective objective = new LearningObjective(
                UUID.randomUUID(),
                command.learningObjectiveText(),
                conceptKey,
                displayName,
                1,
                LearningObjectiveStatus.ACTIVE,
                now, command.visualIdentificationRequired());
        List<MissionMaterial> frozenMaterials = sourceResolution.sources().stream()
                .map(source -> new MissionMaterial(
                        UUID.randomUUID(),
                        source.materialId(),
                        source.materialVersionId(),
                        source.documentNodeId()))
                .toList();
        StudyMission mission = new StudyMission(
                UUID.randomUUID(),
                ownerId,
                command.topicId(),
                command.subtopicId(),
                StudyMissionStatus.ACTIVE,
                reviewId == null ? LearningStage.UNDERSTANDING : LearningStage.RETRIEVAL,
                command.groundingMode(),
                command.availableTimeMinutes(),
                now,
                null,
                null,
                null,
                frozenMaterials,
                List.of(objective),
                List.of(),
                now,
                now,
                reviewId);

        NextLearningAction firstAction = firstAction(mission, sourceCapability(sourceResolution.sources()));
        return new Result(missions.save(mission), firstAction);
    }

    private NextLearningAction firstAction(StudyMission mission, SourceCapability sourceCapability) {
        LearningObjective objective = mission.objectives().getFirst();
        var constraints = constraintsFor(mission.groundingMode());
        if (mission.reviewRecordId() != null) {
            constraints = constraints.withRepetitionIntent(LearningActivityIntent.SPACED_REVIEW);
        }
        String conceptKey = objective.conceptKey() == null ? objective.objectiveText() : objective.conceptKey();
        return learningEngine.decide(new LearningState(mission.id(), objective.id(), conceptKey,
                MissionLifecycleState.ACTIVE, mission.learningState(),
                new LearningEvidenceSnapshot(Map.of(), learningState.historicalFor(mission, objective)),
                sourceCapability, new LearningTimeContext(mission.availableTimeMinutes(), mission.availableTimeMinutes(), 0),
                List.of(), mission.reviewRecordId() == null && learningState.connectionRelevantAtStart(), constraints, null,
                objective.visualIdentificationRequired()));
    }

    private Subtopic resolveSubtopic(UUID subtopicId, UUID topicId, UUID ownerId) {
        if (subtopicId == null) {
            return null;
        }
        return subtopics.findOwnedByIdWithActiveAncestors(subtopicId, ownerId)
                .filter(candidate -> candidate.status() == SubtopicStatus.ACTIVE)
                .filter(candidate -> candidate.topicId().equals(topicId))
                .orElseThrow(SubtopicFailures::notFound);
    }

    static SourceCapability sourceCapability(
            List<StudyMissionSourceCatalog.ResolvedSource> sources) {
        if (sources.isEmpty()) {
            return new SourceCapability(SourceReadiness.INSUFFICIENT, false, false, false);
        }
        SourceReadiness readiness;
        if (sources.stream().anyMatch(source -> source.readiness() == SourceReadiness.FAILED)) {
            readiness = SourceReadiness.FAILED;
        } else if (sources.stream().anyMatch(source -> source.readiness() == SourceReadiness.INSUFFICIENT)) {
            readiness = SourceReadiness.INSUFFICIENT;
        } else if (sources.stream().allMatch(source -> source.readiness() == SourceReadiness.READY)) {
            readiness = SourceReadiness.READY;
        } else {
            readiness = SourceReadiness.LIMITED;
        }
        return new SourceCapability(
                readiness,
                sources.stream().anyMatch(StudyMissionSourceCatalog.ResolvedSource::groundedTextAvailable),
                sources.stream().anyMatch(StudyMissionSourceCatalog.ResolvedSource::visualAvailable),
                sources.stream().anyMatch(StudyMissionSourceCatalog.ResolvedSource::visualReliable));
    }

    private static LearningActionConstraints constraintsFor(StudyMissionGroundingMode groundingMode) {
        return switch (groundingMode) {
            case STRICT_SOURCE -> new LearningActionConstraints(
                    SourceRequirement.REQUIRED,
                    false,
                    false,
                    null,
                    null,
                    LearningActivityIntent.STANDARD);
            case SOURCE_FIRST -> new LearningActionConstraints(
                    SourceRequirement.REQUIRED,
                    false,
                    true,
                    null,
                    null,
                    LearningActivityIntent.STANDARD);
            case GENERAL_KNOWLEDGE -> LearningActionConstraints.unconstrained();
        };
    }

    static ApplicationNotFoundException sourceNotFound() {
        return new ApplicationNotFoundException(
                SOURCE_NOT_FOUND,
                "A selected mission source was not found or is not available.");
    }

    public record Command(
            UUID topicId,
            UUID subtopicId,
            String learningObjectiveText,
            int availableTimeMinutes,
            StudyMissionGroundingMode groundingMode,
            List<SelectedSourceScope> sourceScopes, boolean visualIdentificationRequired, String identificationTarget) {

        public Command(UUID topicId, UUID subtopicId, String learningObjectiveText, int availableTimeMinutes,
                StudyMissionGroundingMode groundingMode, List<SelectedSourceScope> sourceScopes) {
            this(topicId, subtopicId, learningObjectiveText, availableTimeMinutes, groundingMode, sourceScopes, false, null);
        }

        public Command {
            if (topicId == null) {
                throw invalid("topicId must not be null");
            }
            if (learningObjectiveText == null || learningObjectiveText.isBlank()) {
                throw invalid("learningObjectiveText must not be blank");
            }
            if (availableTimeMinutes <= 0) {
                throw invalid("availableTimeMinutes must be positive");
            }
            if (groundingMode == null) {
                throw invalid("groundingMode must not be null");
            }
            if (visualIdentificationRequired) {
                if (identificationTarget == null || identificationTarget.length() > 160
                        || !identificationTarget.strip().matches("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N} '’()/-]*")) {
                    throw invalid("Specify the structure to identify as a single anatomical label");
                }
                identificationTarget = java.text.Normalizer.normalize(identificationTarget.strip(),
                        java.text.Normalizer.Form.NFC).replaceAll(" +", " ");
            } else if (identificationTarget != null) {
                throw invalid("An identification target requires a visual identification objective");
            }
            if (visualIdentificationRequired && (groundingMode == StudyMissionGroundingMode.GENERAL_KNOWLEDGE
                    || sourceScopes == null || sourceScopes.isEmpty())) {
                throw invalid("A visual identification objective requires selected source material");
            }
            if (sourceScopes == null) {
                throw invalid("sourceScopes must not be null");
            }
            for (SelectedSourceScope scope : sourceScopes) {
                if (scope == null) {
                    throw invalid("sourceScopes must not contain null");
                }
            }
            sourceScopes = List.copyOf(sourceScopes);
            Set<SelectedSourceScope> uniqueScopes = new HashSet<>(sourceScopes);
            if (uniqueScopes.size() != sourceScopes.size()) {
                throw invalid("sourceScopes must not contain duplicates");
            }
        }

        private static StartStudyMissionValidationException invalid(String message) {
            return new StartStudyMissionValidationException(message);
        }
    }

    public record SelectedSourceScope(UUID materialId, UUID documentNodeId) {
        public SelectedSourceScope {
            if (materialId == null) {
                throw new StartStudyMissionValidationException("materialId must not be null");
            }
        }
    }

    public record Result(StudyMission mission, NextLearningAction firstAction) {
        public Result {
            Objects.requireNonNull(mission, "mission must not be null");
            Objects.requireNonNull(firstAction, "firstAction must not be null");
        }
    }
}
