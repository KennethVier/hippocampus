package com.hippocampus.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.hippocampus.identity.domain.AuthenticatedUser;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivity;
import com.hippocampus.learning.domain.LearningActivityType;
import com.hippocampus.learning.domain.LearningDifficulty;
import com.hippocampus.learning.domain.LearningEngine;
import com.hippocampus.learning.domain.LearningObjective;
import com.hippocampus.learning.domain.LearningObjectiveStatus;
import com.hippocampus.learning.domain.LearningPolicyConfiguration;
import com.hippocampus.learning.domain.LearningStage;
import com.hippocampus.learning.domain.MissionMaterial;
import com.hippocampus.learning.domain.StudyMission;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.learning.domain.StudyMissionStatus;
import com.hippocampus.learning.port.ActivityResponseContractRepository;
import com.hippocampus.learning.port.ResponseEvaluationPort;
import com.hippocampus.learning.port.StudyMissionRepository;
import com.hippocampus.progress.domain.StudentAttempt;
import com.hippocampus.progress.port.StudentAttemptRepository;
import com.hippocampus.shared.application.error.ApplicationNotFoundException;

class SubmitActivityResponseUseCaseTests {

    private static final Instant NOW = Instant.parse("2026-09-29T12:00:00Z");
    private static final UUID USER_ID = UUID.randomUUID();
    private static final UUID MISSION_ID = UUID.randomUUID();
    private static final UUID ACTIVITY_ID = UUID.randomUUID();
    private static final UUID OBJECTIVE_ID = UUID.randomUUID();
    private static final UUID ARTIFACT_ID = UUID.randomUUID();

    private InMemoryMissions missions;
    private InMemoryAttempts attempts;
    private StubContracts contracts;
    private StubEvaluation evaluation;
    private SubmitActivityResponseUseCase useCase;

    @BeforeEach
    void setUp() {
        missions = new InMemoryMissions(mission(StudyMissionStatus.ACTIVE, "ACTIVE", ACTIVITY_ID));
        attempts = new InMemoryAttempts();
        contracts = new StubContracts();
        evaluation = new StubEvaluation();
        var persistence = attemptPersistence();
        useCase = new SubmitActivityResponseUseCase(
                () -> new AuthenticatedUser(USER_ID), missions, attempts, contracts, evaluation,
                engine(), new StudyMissionLearningStateAssembler(), persistence,
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void correctDeterministicResponseAppendsAttemptAndCompletesActivity() {
        contracts.contract = deterministicContract();

        var result = execute(null, "B");

        assertThat(result.evaluation().outcome().name()).isEqualTo("CORRECT");
        assertThat(result.evaluation().deterministic()).isTrue();
        assertThat(result.attempt().attemptNumber()).isOne();
        assertThat(result.attempt().responseText()).isEqualTo("B");
        assertThat(result.attempt().deterministicResult()).isEqualTo("CORRECT");
        assertThat(result.activity().status()).isEqualTo("COMPLETED");
        assertThat(evaluation.calls).isZero();
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings = {"NONE", "FEEDBACK", "REFLECT"})
    void pilotMissionCompletesAllAssessmentAndClosureStagesWithoutAiGrading(String expiresDuring) {
        missions.current = mission(StudyMissionStatus.ACTIVE, "ACTIVE", ACTIVITY_ID,
                LearningActivityType.UNDERSTAND, LearningActionType.UNDERSTAND, LearningStage.UNDERSTANDING);
        var user = (com.hippocampus.identity.port.CurrentUser) () -> new AuthenticatedUser(USER_ID);
        var clock = Clock.fixed(NOW, ZoneOffset.UTC);
        var engine = engine(true);
        var assembler = new StudyMissionLearningStateAssembler(true);
        var artifactRepository = org.mockito.Mockito.mock(com.hippocampus.learning.port.GeneratedArtifactRepository.class);
        var artifacts = new java.util.HashMap<UUID, com.hippocampus.learning.port.GeneratedArtifactRepository.GeneratedArtifact>();
        org.mockito.Mockito.when(artifactRepository.save(org.mockito.ArgumentMatchers.any())).thenAnswer(call -> {
            com.hippocampus.learning.port.GeneratedArtifactRepository.GeneratedArtifact artifact = call.getArgument(0);
            artifacts.put(artifact.id(), artifact);
            return artifact;
        });
        org.mockito.Mockito.when(artifactRepository.findById(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(call -> Optional.ofNullable(artifacts.get(call.getArgument(0))));
        var artifactContracts = new com.hippocampus.learning.infrastructure.persistence.JsonActivityResponseContractRepository(
                artifactRepository, new tools.jackson.databind.ObjectMapper());
        var source = UUID.randomUUID();
        var materializer = new MaterializeLearningActivityUseCase(user, missions,
                request -> new com.hippocampus.learning.port.ActivityEvidencePort.Evidence(Set.of(source)),
                request -> new com.hippocampus.learning.port.ActivityAiTaskPort.ValidatedContent(
                        "QUESTION", "QUESTION_GENERATION", "Choose the answer", """
                        {"activityType":"MCQ","question":"Choose the answer","expectedAnswer":"Explanation",
                         "expectedConcepts":["Cardiac output"],"options":[{"id":"A"},{"id":"B"}],"correctOption":"B"}
                        """, "STRICT_SOURCE", "SOURCE_GROUNDED_GENERATED",
                        "QUESTION_GENERATION_V2", "2", "fixture", "fixture", null,
                        com.hippocampus.learning.port.ActivityAiTaskPort.ValidationStatus.VALIDATED, true),
                new PersistMaterializedActivity(missions, artifactRepository, (owner, materials, references) ->
                        USER_ID.equals(owner) && Set.of(source).containsAll(references)), clock);
        var continuation = new ContinueStudyMissionUseCase(user, missions, attempts, artifactContracts,
                engine, assembler, materializer, new PersistPresentationCompletion(missions),
                org.mockito.Mockito.mock(ChangeStudyMissionStatusUseCase.class), clock);
        var submission = new SubmitActivityResponseUseCase(user, missions, attempts, artifactContracts,
                null, engine, assembler, attemptPersistence(), clock, true);
        continuation.execute(new ContinueStudyMissionUseCase.Command(MISSION_ID, ACTIVITY_ID));
        for (var stage : List.of(LearningActionType.UNDERSTANDING_CHECK, LearningActionType.RETRIEVE,
                LearningActionType.CONNECT, LearningActionType.APPLY)) {
            var current = missions.current.activities().getLast();
            assertThat(current.representedActionType()).isEqualTo(stage);
            assertThat(submission.execute(new SubmitActivityResponseUseCase.Command(
                    MISSION_ID, current.id(), null, null, "B")).attempt().evaluationStatus()).isEqualTo("CORRECT");
            continuation.execute(new ContinueStudyMissionUseCase.Command(MISSION_ID, current.id()));
        }
        for (var stage : List.of(LearningActionType.FEEDBACK, LearningActionType.REFLECT)) {
            var current = missions.current.activities().getLast();
            assertThat(current.representedActionType()).isEqualTo(stage);
            if (stage.name().equals(expiresDuring)) {
                var expired = new ContinueStudyMissionUseCase(user, missions, attempts, artifactContracts, engine,
                        assembler, materializer, new PersistPresentationCompletion(missions),
                        org.mockito.Mockito.mock(ChangeStudyMissionStatusUseCase.class), Clock.offset(clock, java.time.Duration.ofHours(1)));
                int activityCount = missions.current.activities().size();
                expired.execute(new ContinueStudyMissionUseCase.Command(MISSION_ID, current.id()));
                assertThat(missions.current.activities()).hasSize(activityCount);
                assertThat(missions.current.completedAt()).isEqualTo(NOW.plusSeconds(3600));
                break;
            }
            continuation.execute(new ContinueStudyMissionUseCase.Command(MISSION_ID, current.id()));
        }
        assertThat(missions.current.status()).isEqualTo(StudyMissionStatus.COMPLETED);
        assertThat(attempts.appended).hasSize(4);
    }

    @Test
    void pilotRejectsFreeTextAndUnknownOptionsBeforeWritingAndGradesKnownChoiceWithoutAi() {
        useCase = new SubmitActivityResponseUseCase(
                () -> new AuthenticatedUser(USER_ID), missions, attempts, contracts, null,
                engine(), new StudyMissionLearningStateAssembler(), attemptPersistence(),
                Clock.fixed(NOW, ZoneOffset.UTC), true);
        contracts.contract = aiContract();
        assertReason(() -> execute("answer", null), ActivityResponseException.Reason.INVALID_RESPONSE);

        contracts.contract = new ActivityResponseContractRepository.ResponseContract(
                "Which option is correct?", List.of("preload"), "Option B", "B", "Feedback", List.of("A", "B"));
        assertReason(() -> execute(null, "C"), ActivityResponseException.Reason.INVALID_RESPONSE);
        assertThat(attempts.appended).isEmpty();

        var result = execute(null, "B");
        assertThat(result.evaluation().outcome().name()).isEqualTo("CORRECT");
        assertThat(result.attempt().deterministicResult()).isEqualTo("CORRECT");
    }

    @Test
    void pilotWhitespaceAliasDistractorCannotReceiveCorrectOrPositiveEvidence() {
        var artifactRepository = org.mockito.Mockito.mock(
                com.hippocampus.learning.port.GeneratedArtifactRepository.class);
        var artifact = new com.hippocampus.learning.port.GeneratedArtifactRepository.GeneratedArtifact(
                ARTIFACT_ID, USER_ID, "QUESTION", "QUESTION_GENERATION", "Choose the answer", """
                {"activityType":"MCQ","question":"Choose the answer","expectedAnswer":"Explanation",
                 "expectedConcepts":["Cardiac output"],"options":[{"id":"B"},{"id":" B "}],"correctOption":"B"}
                """, "STRICT_SOURCE", "SOURCE_GROUNDED_GENERATED",
                "QUESTION_GENERATION_V2", "2", "fixture", "fixture", null, "VALIDATED", true, NOW);
        org.mockito.Mockito.when(artifactRepository.findById(ARTIFACT_ID)).thenReturn(Optional.of(artifact));
        var jsonContracts = new com.hippocampus.learning.infrastructure.persistence.JsonActivityResponseContractRepository(
                artifactRepository, new tools.jackson.databind.ObjectMapper());

        var recordedEvents = new ArrayList<com.hippocampus.progress.domain.EvidenceEvent>();
        var savedSummaries = new java.util.LinkedHashMap<
                com.hippocampus.progress.domain.EvidenceProjectionKey,
                com.hippocampus.progress.domain.LearningEvidence>();
        com.hippocampus.progress.port.EvidenceEventRepository events =
                new com.hippocampus.progress.port.EvidenceEventRepository() {
                    @Override
                    public com.hippocampus.progress.domain.EvidenceEvent append(
                            com.hippocampus.progress.domain.EvidenceEvent event) {
                        recordedEvents.add(event);
                        return event;
                    }

                    @Override
                    public List<com.hippocampus.progress.domain.EvidenceEvent> findByProjectionKey(
                            com.hippocampus.progress.domain.EvidenceProjectionKey key) {
                        return recordedEvents.stream()
                                .filter(event -> event.userId().equals(key.userId())
                                        && event.topicId().equals(key.topicId())
                                        && java.util.Objects.equals(event.subtopicId(), key.subtopicId())
                                        && java.util.Objects.equals(event.conceptKey(), key.conceptKey()))
                                .toList();
                    }
                };
        com.hippocampus.progress.port.LearningEvidenceRepository summaries =
                new com.hippocampus.progress.port.LearningEvidenceRepository() {
                    @Override
                    public com.hippocampus.progress.domain.LearningEvidence lockOrCreate(
                            com.hippocampus.progress.domain.EvidenceProjectionKey key,
                            UUID initialId, Instant persistedAt) {
                        return savedSummaries.computeIfAbsent(key, k ->
                                new com.hippocampus.progress.domain.LearningEvidence(
                                        initialId, k,
                                        com.hippocampus.progress.domain.EvidenceState.INSUFFICIENT_EVIDENCE,
                                        0, null, persistedAt));
                    }

                    @Override
                    public com.hippocampus.progress.domain.LearningEvidence save(
                            com.hippocampus.progress.domain.LearningEvidence evidence) {
                        savedSummaries.put(evidence.projectionKey(), evidence);
                        return evidence;
                    }
                };

        useCase = new SubmitActivityResponseUseCase(
                () -> new AuthenticatedUser(USER_ID), missions, attempts, jsonContracts, null,
                engine(true), new StudyMissionLearningStateAssembler(true),
                new PersistActivityResponse(missions, attempts, events, summaries,
                        new com.hippocampus.progress.domain.EvidenceProjector()),
                Clock.fixed(NOW, ZoneOffset.UTC), true);

        var distractorResult = execute(null, " B ");

        assertThat(distractorResult.evaluation().outcome().name()).isEqualTo("INCORRECT");
        assertThat(distractorResult.evaluation().correctConcepts()).isEmpty();
        assertThat(distractorResult.attempt().evaluationStatus()).isEqualTo("INCORRECT");
        assertThat(distractorResult.attempt().deterministicResult()).isEqualTo("INCORRECT");
        assertThat(recordedEvents).singleElement().satisfies(event ->
                assertThat(event.outcome()).isEqualTo(com.hippocampus.progress.domain.EvidenceOutcome.INCORRECT));
        assertThat(savedSummaries.values()).singleElement().satisfies(evidence -> {
            assertThat(evidence.state()).isEqualTo(
                    com.hippocampus.progress.domain.EvidenceState.INSUFFICIENT_EVIDENCE);
            assertThat(evidence.supportingEventCount()).isOne();
        });

        missions.current = mission(StudyMissionStatus.ACTIVE, "ACTIVE", ACTIVITY_ID);
        attempts.appended.clear();
        recordedEvents.clear();
        savedSummaries.clear();

        var exactResult = execute(null, "B");

        assertThat(exactResult.evaluation().outcome().name()).isEqualTo("CORRECT");
        assertThat(exactResult.attempt().deterministicResult()).isEqualTo("CORRECT");
        assertThat(recordedEvents).singleElement().satisfies(event ->
                assertThat(event.outcome()).isEqualTo(com.hippocampus.progress.domain.EvidenceOutcome.CORRECT));
        assertThat(savedSummaries.values()).singleElement().satisfies(evidence ->
                assertThat(evidence.state()).isEqualTo(com.hippocampus.progress.domain.EvidenceState.DEVELOPING));
    }

    @Test
    void deterministicResponsePersistsSelectedOptionWhenResponseTextIsAlsoSupplied() {
        contracts.contract = deterministicContract();

        var result = execute("A", "B");

        assertThat(result.evaluation().outcome().name()).isEqualTo("CORRECT");
        assertThat(result.attempt().responseText()).isEqualTo("B");
    }

    @Test
    void incompleteAiResponseIsIncorrectWithValidatedFeedbackAndAppendsAttempt() {
        contracts.contract = aiContract();
        evaluation.result = aiResult(ResponseEvaluationPort.Outcome.INCORRECT);

        var result = execute("Some correct physiology", null);

        assertThat(result.evaluation().outcome().name()).isEqualTo("INCORRECT");
        assertThat(result.evaluation().feedback()).isEqualTo("Target preload more precisely.");
        assertThat(result.attempt().evaluationStatus()).isEqualTo("INCORRECT");
        assertThat(result.attempt().deterministicResult()).isNull();
        assertThat(evaluation.calls).isOne();
    }

    @Test
    void connectResponseUsesTheNormalValidatedEvaluationAndAttemptFlow() {
        missions.current = mission(
                StudyMissionStatus.ACTIVE, "ACTIVE", ACTIVITY_ID,
                LearningActivityType.CONNECT, LearningActionType.CONNECT, LearningStage.CONNECTION);
        contracts.contract = new ActivityResponseContractRepository.ResponseContract(
                "Explain how preload influences stroke volume.",
                List.of("Preload", "Stroke volume"),
                "Greater preload increases ventricular stretch and stroke volume.",
                null,
                "Reference answer");

        var result = execute("Greater filling stretches the ventricle and increases ejection.", null);

        assertThat(result.activity().status()).isEqualTo("COMPLETED");
        assertThat(result.attempt().responseText())
                .isEqualTo("Greater filling stretches the ventricle and increases ejection.");
        assertThat(evaluation.request.question())
                .isEqualTo("Explain how preload influences stroke volume.");
        assertThat(evaluation.request.expectedConcepts())
                .containsExactly("Preload", "Stroke volume");
        assertThat(evaluation.calls).isOne();
    }

    @Test
    void invalidResponseIsRejectedWithoutPersistence() {
        contracts.contract = aiContract();

        assertReason(() -> execute(" ", null), ActivityResponseException.Reason.INVALID_RESPONSE);
        assertThat(attempts.appended).isEmpty();
        assertThat(missions.saveCalls).isZero();
    }

    @Test
    void aiFailureAndInvalidAiResultDoNotPersistProgression() {
        contracts.contract = aiContract();
        evaluation.failure = new RuntimeException("provider body must remain private");

        assertReason(
                () -> execute("answer", null),
                ActivityResponseException.Reason.EXTERNAL_EVALUATION_FAILED);
        assertThat(attempts.appended).isEmpty();
        assertThat(missions.saveCalls).isZero();

        evaluation.failure = null;
        evaluation.result = new ResponseEvaluationPort.Result(
                ResponseEvaluationPort.Outcome.CORRECT, List.of(), List.of(), List.of(),
                "feedback", ResponseEvaluationPort.Certainty.SUFFICIENT,
                ResponseEvaluationPort.RecommendedAction.CONTINUE, false);
        assertReason(
                () -> execute("answer", null),
                ActivityResponseException.Reason.INVALID_EVALUATION);
        assertThat(attempts.appended).isEmpty();
        assertThat(missions.saveCalls).isZero();
    }

    @Test
    void genuineUnassessabilityAndLimitedCertaintyNeverWriteEducationalState() {
        contracts.contract = aiContract();
        evaluation.failure = new com.hippocampus.ai.application.validation.ResponseEvaluationUnavailableException(
                com.hippocampus.ai.domain.ResponseEvaluationAssessability.AMBIGUOUS_RESPONSE);
        assertReason(() -> execute("Ambiguous response", null), ActivityResponseException.Reason.EXTERNAL_EVALUATION_FAILED);
        assertThat(attempts.appended).isEmpty();
        assertThat(missions.saveCalls).isZero();
        evaluation.failure = null;
        evaluation.result = new ResponseEvaluationPort.Result(ResponseEvaluationPort.Outcome.INCORRECT,
                List.of(), List.of("Gap"), List.of(), "Cannot assess safely", ResponseEvaluationPort.Certainty.LIMITED,
                ResponseEvaluationPort.RecommendedAction.MANUAL_REVIEW, true);
        assertReason(() -> execute("Ambiguous response", null), ActivityResponseException.Reason.INVALID_EVALUATION);
        assertThat(attempts.appended).isEmpty();
        assertThat(missions.saveCalls).isZero();
    }

    @Test
    void inactiveAndForeignMissionsFailClosed() {
        missions.current = mission(StudyMissionStatus.PAUSED, "ACTIVE", ACTIVITY_ID);
        assertReason(
                () -> execute("answer", null),
                ActivityResponseException.Reason.MISSION_NOT_ACTIVE);

        missions.visible = false;
        assertThatThrownBy(() -> execute("answer", null))
                .isInstanceOf(ApplicationNotFoundException.class)
                .hasMessage("Study mission was not found.");
    }

    @Test
    void nonCurrentAndForeignActivityIdentifiersAreRejected() {
        UUID otherActivity = UUID.randomUUID();
        assertReason(
                () -> useCase.execute(new SubmitActivityResponseUseCase.Command(
                        MISSION_ID, otherActivity, "answer", null, null)),
                ActivityResponseException.Reason.ACTIVITY_NOT_CURRENT);
    }

    @Test
    void retryUsesNextImmutableAttemptNumber() {
        contracts.contract = deterministicContract();
        attempts.appended.add(attempt(1, "INCORRECT"));

        var result = execute(null, "B");

        assertThat(result.attempt().attemptNumber()).isEqualTo(2);
        assertThat(attempts.appended).extracting(StudentAttempt::attemptNumber)
                .containsExactly(1, 2);
    }

    @Test
    void duplicateSubmissionIsRejectedBeforeEvaluation() {
        missions.current = mission(StudyMissionStatus.ACTIVE, "COMPLETED", ACTIVITY_ID);

        assertReason(
                () -> execute("answer", null),
                ActivityResponseException.Reason.ACTIVITY_ALREADY_COMPLETED);
        assertThat(evaluation.calls).isZero();
    }

    @Test
    void staleConcurrentSubmissionIsRejectedAtomically() {
        contracts.contract = deterministicContract();
        missions.staleOnLock = true;

        assertReason(
                () -> execute(null, "B"),
                ActivityResponseException.Reason.STALE_SUBMISSION);
        assertThat(attempts.appended).isEmpty();
        assertThat(missions.saveCalls).isZero();
    }

    @Test
    void missingOrUnvalidatedActivityContractFailsClosed() {
        contracts.contract = null;

        assertReason(
                () -> execute("answer", null),
                ActivityResponseException.Reason.EVALUATION_CONTRACT_NOT_FOUND);
        assertThat(attempts.appended).isEmpty();
    }

    private SubmitActivityResponseUseCase.Result execute(String response, String selectedOption) {
        return useCase.execute(new SubmitActivityResponseUseCase.Command(
                MISSION_ID, ACTIVITY_ID, response, null, selectedOption));
    }

    private static void assertReason(
            org.assertj.core.api.ThrowableAssert.ThrowingCallable operation,
            ActivityResponseException.Reason reason) {
        assertThatThrownBy(operation)
                .isInstanceOf(ActivityResponseException.class)
                .extracting(failure -> ((ActivityResponseException) failure).reason())
                .isEqualTo(reason);
    }

    private static ActivityResponseContractRepository.ResponseContract deterministicContract() {
        return new ActivityResponseContractRepository.ResponseContract(
                "Which option is correct?", List.of("preload"), "Option B", "B", "Correct: B.");
    }

    private static ActivityResponseContractRepository.ResponseContract aiContract() {
        return new ActivityResponseContractRepository.ResponseContract(
                "Explain cardiac output.", List.of("preload", "afterload"),
                "Cardiac output depends on rate and stroke volume.", null, "Reference answer");
    }

    private static ResponseEvaluationPort.Result aiResult(ResponseEvaluationPort.Outcome outcome) {
        return new ResponseEvaluationPort.Result(
                outcome, List.of("cardiac output"), List.of("preload"), List.of(),
                "Target preload more precisely.", ResponseEvaluationPort.Certainty.SUFFICIENT,
                ResponseEvaluationPort.RecommendedAction.TARGETED_EXPLANATION, true);
    }

    private PersistActivityResponse attemptPersistence() {
        var events = org.mockito.Mockito.mock(com.hippocampus.progress.port.EvidenceEventRepository.class);
        var summaries = org.mockito.Mockito.mock(com.hippocampus.progress.port.LearningEvidenceRepository.class);
        org.mockito.Mockito.when(summaries.lockOrCreate(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenAnswer(call ->
                new com.hippocampus.progress.domain.LearningEvidence(call.getArgument(1), call.getArgument(0),
                        com.hippocampus.progress.domain.EvidenceState.INSUFFICIENT_EVIDENCE,
                        0, null, call.getArgument(2)));
        return new PersistActivityResponse(missions, attempts, events, summaries,
                new com.hippocampus.progress.domain.EvidenceProjector());
    }

    private static LearningEngine engine() {
        return engine(false);
    }

    private static LearningEngine engine(boolean pilot) {
        EnumMap<LearningActionType, Integer> durations = new EnumMap<>(LearningActionType.class);
        for (LearningActionType type : LearningActionType.values()) {
            durations.put(type, 2);
        }
        return new LearningEngine(new LearningPolicyConfiguration(2, 3, 4, 5, 2, 3, durations), pilot);
    }

    private static StudyMission mission(
            StudyMissionStatus status, String activityStatus, UUID currentActivityId) {
        return mission(
                status, activityStatus, currentActivityId,
                LearningActivityType.RETRIEVE, LearningActionType.RETRIEVE, LearningStage.RETRIEVAL);
    }

    private static StudyMission mission(
            StudyMissionStatus status,
            String activityStatus,
            UUID currentActivityId,
            LearningActivityType activityType,
            LearningActionType actionType,
            LearningStage stage) {
        LearningActivity activity = new LearningActivity(
                ACTIVITY_ID, OBJECTIVE_ID, activityType,
                actionType, "recall", "retrieval-v1", activityStatus,
                LearningDifficulty.FOUNDATIONAL, 1, ARTIFACT_ID, true,
                NOW.minusSeconds(60), "COMPLETED".equals(activityStatus) ? NOW.minusSeconds(1) : null,
                NOW.minusSeconds(120), Set.of());
        return new StudyMission(
                MISSION_ID, USER_ID, UUID.randomUUID(), null, status,
                stage, StudyMissionGroundingMode.STRICT_SOURCE, 30,
                NOW.minusSeconds(300), null, null, currentActivityId,
                List.of(new MissionMaterial(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), null)),
                List.of(new LearningObjective(
                        OBJECTIVE_ID, "Explain cardiac output", "cardiac-output", "Cardiac output",
                        1, LearningObjectiveStatus.ACTIVE, NOW.minusSeconds(300))),
                List.of(activity), NOW.minusSeconds(300), NOW.minusSeconds(30));
    }

    private static StudentAttempt attempt(int number, String status) {
        return new StudentAttempt(
                UUID.randomUUID(), USER_ID, ACTIVITY_ID, number, "prior", null,
                NOW.minusSeconds(20), status, null, status, NOW.minusSeconds(20));
    }

    private static final class InMemoryMissions implements StudyMissionRepository {
        private StudyMission current;
        private boolean visible = true;
        private boolean staleOnLock;
        private int saveCalls;

        private InMemoryMissions(StudyMission current) {
            this.current = current;
        }

        @Override
        public StudyMission save(StudyMission mission) {
            saveCalls++;
            current = mission;
            return mission;
        }

        @Override
        public Optional<StudyMission> findOwnedById(UUID missionId, UUID ownerId) {
            return visible && current.id().equals(missionId) && current.userId().equals(ownerId)
                    ? Optional.of(current) : Optional.empty();
        }

        @Override
        public Optional<StudyMission> findOwnedByIdForUpdate(UUID missionId, UUID ownerId) {
            if (staleOnLock) {
                current = new StudyMission(
                        current.id(), current.userId(), current.topicId(), current.subtopicId(),
                        current.status(), current.learningState(), current.groundingMode(),
                        current.availableTimeMinutes(), current.startedAt(), current.completedAt(),
                        current.stoppedAt(), current.currentActivityId(), current.materials(),
                        current.objectives(), current.activities(), current.createdAt(),
                        current.updatedAt().plusSeconds(1));
            }
            return findOwnedById(missionId, ownerId);
        }
    }

    private static final class InMemoryAttempts implements StudentAttemptRepository {
        private final List<StudentAttempt> appended = new ArrayList<>();

        @Override
        public StudentAttempt append(StudentAttempt attempt) {
            appended.add(attempt);
            return attempt;
        }

        @Override
        public List<StudentAttempt> findOwnedByActivity(UUID activityId, UUID ownerId) {
            return appended.stream()
                    .filter(attempt -> attempt.learningActivityId().equals(activityId))
                    .filter(attempt -> attempt.userId().equals(ownerId))
                    .toList();
        }
    }

    private static final class StubContracts implements ActivityResponseContractRepository {
        private ResponseContract contract = aiContract();

        @Override
        public Optional<ResponseContract> findValidatedForActivity(
                UUID activityId, UUID artifactId, UUID ownerId) {
            return Optional.ofNullable(contract);
        }
    }

    private static final class StubEvaluation implements ResponseEvaluationPort {
        private Result result = aiResult(Outcome.CORRECT);
        private RuntimeException failure;
        private int calls;
        private Request request;

        @Override
        public Result evaluate(Request request) {
            calls++;
            this.request = request;
            if (failure != null) {
                throw failure;
            }
            return result;
        }
    }
}
