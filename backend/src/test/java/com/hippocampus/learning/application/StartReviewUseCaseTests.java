package com.hippocampus.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.support.TransactionOperations;

import com.hippocampus.identity.domain.AuthenticatedUser;
import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.learning.domain.AttemptOutcome;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivity;
import com.hippocampus.learning.domain.LearningActivityType;
import com.hippocampus.learning.domain.LearningDifficulty;
import com.hippocampus.learning.domain.LearningEngine;
import com.hippocampus.learning.domain.LearningPolicyConfiguration;
import com.hippocampus.learning.domain.LearningStage;
import com.hippocampus.learning.domain.SourceReadiness;
import com.hippocampus.learning.domain.StudyMission;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.learning.domain.Topic;
import com.hippocampus.learning.domain.TopicStatus;
import com.hippocampus.learning.port.StudyMissionRepository;
import com.hippocampus.learning.port.StudyMissionSourceCatalog;
import com.hippocampus.learning.port.SubtopicRepository;
import com.hippocampus.learning.port.TopicRepository;
import com.hippocampus.progress.domain.EvidenceEventType;
import com.hippocampus.progress.domain.StudentAttempt;
import com.hippocampus.review.domain.ReviewPolicy;
import com.hippocampus.review.domain.ReviewRecord;
import com.hippocampus.review.port.ReviewRepository;
import com.hippocampus.shared.application.error.ApplicationNotFoundException;
import com.hippocampus.shared.domain.error.DomainConflictException;

class StartReviewUseCaseTests {
    private static final Instant NOW = Instant.parse("2026-12-01T03:00:00Z");
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final UUID owner = UUID.randomUUID();
    private final UUID topic = UUID.randomUUID();
    private final UUID subtopic = UUID.randomUUID();
    private final UUID reviewId = UUID.randomUUID();
    private final CurrentUser currentUser = () -> new AuthenticatedUser(owner);
    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final StudyMissionSourceCatalog sources = mock(StudyMissionSourceCatalog.class);
    private final TopicRepository topics = mock(TopicRepository.class);
    private final StudyMissionRepository missions = mock(StudyMissionRepository.class);
    private final MaterializeLearningActivityUseCase materializer = mock(MaterializeLearningActivityUseCase.class);
    private final LearningEngine engine = engine();
    private final StartStudyMissionUseCase startMission = new StartStudyMissionUseCase(currentUser,
            topics, mock(SubtopicRepository.class), sources, missions, engine, clock);
    private final StartReviewUseCase start = new StartReviewUseCase(currentUser, reviews, missions, startMission,
            materializer, TransactionOperations.withoutTransaction(), clock);

    @Test
    void beginsWithRetrievalForTheExactTargetAndUsesTheEngineForCorrection() {
        var review = review(ReviewPolicy.Status.AVAILABLE, NOW, Set.of(UUID.randomUUID()));
        var material = new StudyMissionSourceCatalog.ResolvedSource(UUID.randomUUID(), UUID.randomUUID(),
                UUID.randomUUID(), SourceReadiness.READY, true, false, false);
        when(reviews.findOwnedForStart(owner, reviewId)).thenReturn(Optional.of(review));
        when(sources.resolveForTopic(owner, topic)).thenReturn(new StudyMissionSourceCatalog.Resolution(List.of(material)));
        when(missions.save(any())).thenAnswer(call -> call.getArgument(0));

        when(sources.resolve(owner, topic, List.of(new StudyMissionSourceCatalog.SourceSelection(
                material.materialId(), material.documentNodeId()))))
                .thenReturn(Optional.of(new StudyMissionSourceCatalog.Resolution(List.of(material))));
        UUID missionId = start.execute(reviewId);

        var saved = ArgumentCaptor.forClass(StudyMission.class);
        verify(missions).save(saved.capture());
        var mission = saved.getValue();
        assertThat(mission.reviewRecordId()).isEqualTo(reviewId);
        assertThat(mission.subtopicId()).isEqualTo(subtopic);
        assertThat(mission.learningState()).isEqualTo(LearningStage.RETRIEVAL);
        assertThat(mission.objectives().getFirst().conceptKey()).isEqualTo("concept:exact");
        assertThat(mission.materials().getFirst().documentNodeId()).isEqualTo(material.documentNodeId());
        verify(reviews).markStarted(review, missionId, NOW);
        var initial = ArgumentCaptor.forClass(MaterializeLearningActivityUseCase.Command.class);
        verify(materializer).executeInitialReviewActivity(initial.capture());
        assertThat(initial.getValue().action().actionType()).isEqualTo(LearningActionType.RETRIEVE);
        var retrieval = new LearningActivity(UUID.randomUUID(), mission.objectives().getFirst().id(),
                LearningActivityType.RETRIEVE, LearningActionType.RETRIEVE, null, null, "PENDING",
                LearningDifficulty.FOUNDATIONAL, 1, null, true, null, null, NOW, Set.of());
        var active = new StudyMission(mission.id(), owner, topic, subtopic, mission.status(), mission.learningState(),
                mission.groundingMode(), 30, NOW, null, null, retrieval.id(), mission.materials(), mission.objectives(),
                List.of(retrieval), NOW, NOW, reviewId);
        when(reviews.findSupportingEventType(owner, reviewId, missionId))
                .thenReturn(Optional.of(EvidenceEventType.RETRIEVAL_ATTEMPT));
        var assembler = new StudyMissionLearningStateAssembler(true, reviews);
        assertThat(engine.decide(assembler.assembleForSubmission(
                active, retrieval, Map.of(), AttemptOutcome.INCORRECT, NOW)).actionType())
                .isEqualTo(LearningActionType.UNDERSTAND);
        assertThat(engine.decide(assembler.assembleForSubmission(
                active, retrieval, Map.of(), AttemptOutcome.CORRECT, NOW)).actionType())
                .isEqualTo(LearningActionType.FEEDBACK);

        var explanation = new LearningActivity(UUID.randomUUID(), retrieval.learningObjectiveId(),
                LearningActivityType.UNDERSTAND, LearningActionType.UNDERSTAND, null, null, "COMPLETED",
                LearningDifficulty.FOUNDATIONAL, 2, null, true, NOW, NOW, NOW, Set.of());
        var corrective = new StudyMission(mission.id(), owner, topic, subtopic, mission.status(),
                LearningStage.UNDERSTANDING, mission.groundingMode(), 30, NOW, null, null, explanation.id(),
                mission.materials(), mission.objectives(), List.of(retrieval, explanation), NOW, NOW, reviewId);
        var failedAttempt = new StudentAttempt(UUID.randomUUID(), owner, retrieval.id(), 1, "B", null,
                NOW, "INCORRECT", null, "INCORRECT", NOW);
        assertThat(engine.decide(assembler.assembleFromPersistedAttempts(
                corrective, explanation, Map.of(retrieval.id(), List.of(failedAttempt)), NOW)).actionType())
                .isEqualTo(LearningActionType.UNDERSTANDING_CHECK);

        when(reviews.findSupportingEventType(owner, reviewId, missionId))
                .thenReturn(Optional.of(EvidenceEventType.VISUAL_IDENTIFICATION));
        assertThatThrownBy(() -> assembler.assembleForSubmission(
                active, retrieval, Map.of(), AttemptOutcome.CORRECT, NOW))
                .isInstanceOf(DomainConflictException.class)
                .hasMessageContaining("Visual identification");
    }

    @Test
    void rejectsMissingFutureAndUnsupportedReviewsBeforeAccessingSources() {
        when(reviews.findOwnedForStart(owner, reviewId)).thenReturn(Optional.empty(),
                Optional.of(review(ReviewPolicy.Status.AVAILABLE, NOW.plusNanos(1), Set.of(UUID.randomUUID()))),
                Optional.of(review(ReviewPolicy.Status.AVAILABLE, NOW, Set.of())));

        assertThatThrownBy(() -> start.execute(reviewId)).isInstanceOf(ApplicationNotFoundException.class);
        assertThatThrownBy(() -> start.execute(reviewId)).isInstanceOf(DomainConflictException.class);
        assertThatThrownBy(() -> start.execute(reviewId)).isInstanceOf(DomainConflictException.class);
        verifyNoInteractions(sources, missions, materializer);
    }

    @Test
    void preservesTheNormalMissionOpeningAndConcept() {
        when(topics.findOwnedByIdWithActiveSubject(topic, owner)).thenReturn(Optional.of(
                new Topic(topic, UUID.randomUUID(), "Physiology", null, TopicStatus.ACTIVE, NOW, NOW)));
        when(sources.resolve(owner, topic, List.of()))
                .thenReturn(Optional.of(new StudyMissionSourceCatalog.Resolution(List.of())));
        when(missions.save(any())).thenAnswer(call -> call.getArgument(0));

        var result = startMission.execute(new StartStudyMissionUseCase.Command(topic, null, "Explain physiology",
                30, StudyMissionGroundingMode.GENERAL_KNOWLEDGE, List.of()));

        assertThat(result.firstAction().actionType()).isEqualTo(LearningActionType.UNDERSTAND);
        assertThat(result.mission().learningState()).isEqualTo(LearningStage.UNDERSTANDING);
        assertThat(result.mission().reviewRecordId()).isNull();
        assertThat(result.mission().objectives().getFirst().conceptKey()).isEqualTo("topic:" + topic);
        verifyNoInteractions(reviews, materializer);
    }

    private ReviewRecord review(ReviewPolicy.Status status, Instant eligible, Set<UUID> events) {
        return new ReviewRecord(reviewId, new ReviewPolicy.Target(owner, topic, subtopic, "concept:exact"),
                "Topic", "Subtopic", status, ReviewPolicy.Priority.HIGH, ReviewPolicy.Reason.RECENT_INCORRECT,
                eligible, null, null, NOW, NOW, null, events, EvidenceEventType.RETRIEVAL_ATTEMPT);
    }

    private static LearningEngine engine() {
        var durations = new EnumMap<LearningActionType, Integer>(LearningActionType.class);
        for (var action : LearningActionType.values()) {
            durations.put(action, 2);
        }
        return new LearningEngine(new LearningPolicyConfiguration(2, 3, 4, 5, 2, 3, durations), true);
    }
}
