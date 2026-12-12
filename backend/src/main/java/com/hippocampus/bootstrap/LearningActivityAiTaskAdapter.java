package com.hippocampus.bootstrap;

import java.util.ArrayList;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionException;

import com.hippocampus.ai.application.routing.ProviderRouteUnavailableException;
import java.util.Objects;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.hippocampus.ai.application.AiExecutionOrchestrator;
import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.request.AiRequestPriority;
import com.hippocampus.ai.application.validation.AiSchemaValidationException;
import com.hippocampus.ai.domain.ActivityType;
import com.hippocampus.ai.domain.VisualIdentificationInput;
import com.hippocampus.ai.domain.VisualIdentificationResult;
import com.hippocampus.rag.application.LoadEvidenceImage;
import com.hippocampus.ai.domain.ApplicationDifficulty;
import com.hippocampus.ai.domain.ApplicationLevel;
import com.hippocampus.ai.domain.AiOutputContract;
import com.hippocampus.ai.domain.AiTaskContext;
import com.hippocampus.ai.domain.AiTaskRequest;
import com.hippocampus.ai.domain.AiTaskType;
import com.hippocampus.ai.domain.ConceptConnectionInput;
import com.hippocampus.ai.domain.ConceptConnectionV2Result;
import com.hippocampus.ai.domain.ContextualApplicationInput;
import com.hippocampus.ai.domain.ContextualApplicationResult;
import com.hippocampus.ai.domain.ExplanationInput;
import com.hippocampus.ai.domain.ExplanationMode;
import com.hippocampus.ai.domain.ExplanationResult;
import com.hippocampus.ai.domain.LearnerContext;
import com.hippocampus.ai.domain.QuestionDifficulty;
import com.hippocampus.ai.domain.QuestionGenerationInput;
import com.hippocampus.ai.domain.QuestionGenerationResult;
import com.hippocampus.ai.domain.ValidatedAiResult;
import com.hippocampus.ai.infrastructure.learning.AiTaskExecutionOptions;
import com.hippocampus.ai.infrastructure.learning.AiTaskExecutionPolicy;
import com.hippocampus.learning.domain.LearningActionType;
import com.hippocampus.learning.domain.LearningActivityIntent;
import com.hippocampus.learning.domain.ApplicationActivityLevel;
import com.hippocampus.learning.domain.LearningDifficulty;
import com.hippocampus.learning.domain.RetrievalActivityType;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;
import com.hippocampus.learning.port.ActivityAiTaskPort;
import com.hippocampus.learning.port.ActivityEvidencePort;
import com.hippocampus.rag.domain.EvidencePackage;
import com.hippocampus.rag.domain.GroundingMode;

public final class LearningActivityAiTaskAdapter implements ActivityAiTaskPort {

    private final AiExecutionOrchestrator orchestrator;
    private final AiTaskExecutionPolicy executionPolicy;
    private final ObjectMapper objectMapper;
    private final LoadEvidenceImage images;
    private final boolean deterministicPilot;

    public LearningActivityAiTaskAdapter(
            AiExecutionOrchestrator orchestrator,
            AiTaskExecutionPolicy executionPolicy,
            ObjectMapper objectMapper) {
        this(orchestrator, executionPolicy, objectMapper, false);
    }

    LearningActivityAiTaskAdapter(
            AiExecutionOrchestrator orchestrator,
            AiTaskExecutionPolicy executionPolicy,
            ObjectMapper objectMapper,
            boolean deterministicPilot) {
        this(orchestrator, executionPolicy, objectMapper, deterministicPilot, null);
    }

    LearningActivityAiTaskAdapter(AiExecutionOrchestrator orchestrator, AiTaskExecutionPolicy executionPolicy,
            ObjectMapper objectMapper, boolean deterministicPilot, LoadEvidenceImage images) {
        this.images = images;
        this.deterministicPilot = deterministicPilot;
        this.orchestrator = Objects.requireNonNull(orchestrator, "orchestrator must not be null");
        this.executionPolicy = Objects.requireNonNull(
                executionPolicy, "executionPolicy must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    public ValidatedContent execute(Request request) {
        Objects.requireNonNull(request, "request must not be null");
        EvidencePackage evidencePackage = evidencePackage(request.evidence());
        if (request.constraints().visualRequired()) {
            try {
                return identify(request, (RagActivityEvidencePayload) request.evidence().payload());
            } catch (CompletionException exception) {
                if (exception.getCause() instanceof Error error) throw error;
                throw new VisualUnavailable(exception.getCause());
            } catch (ProviderRouteUnavailableException | AiSchemaValidationException | IllegalArgumentException exception) {
                throw new VisualUnavailable(exception);
            }
        }
        AiTaskRequest<?> aiRequest = aiRequest(request, evidencePackage);
        AiTaskExecutionOptions executionOptions = executionPolicy.optionsFor(aiRequest.taskType());
        ValidatedAiResult<?> validated = orchestrator.execute(
                        aiRequest,
                        priority(aiRequest.taskType()),
                        executionOptions.tokenBudget(),
                        executionOptions.routingCandidates(),
                        executionOptions.routingPreference())
                .join();
        ValidatedAiResult.ExecutionMetadata metadata = Objects.requireNonNull(
                validated.executionMetadata(), "validated AI result has no execution metadata");

        return switch (validated.result()) {
            case ExplanationResult explanation -> {
                if (explanation.supplementalKnowledgeUsed()
                        && !request.constraints().supplementalKnowledgeAllowed()) {
                    throw new AiSchemaValidationException(
                            AiOutputContract.EXPLANATION,
                            AiSchemaValidationException.Reason.BUSINESS_RULE_VIOLATION);
                }
                if (request.visualAlternative()) {
                    var limitations = new ArrayList<>(explanation.limitations());
                    limitations.add("A reliable figure for this objective is unavailable. This activity reviews the concept in text.");
                    explanation = new ExplanationResult(explanation.concept(), explanation.explanation(),
                            explanation.keyPoints(), explanation.prerequisitesUsed(), explanation.sourceReferences(),
                            explanation.supplementalKnowledgeUsed(), limitations);
                }
                yield content(
                        "EXPLANATION", AiTaskType.EXPLANATION, explanation.explanation(),
                        explanation, request.groundingMode(), metadata, true,
                        explanation.supplementalKnowledgeUsed());
            }
            case QuestionGenerationResult question -> {
                ActivityType requestedType = deterministicPilot ? ActivityType.MCQ
                        : map(request.constraints().retrievalActivityType());
                if (question.activityType() != requestedType) {
                    throw new IllegalArgumentException(
                            "generated retrieval activity type does not match the requested type");
                }
                if (deterministicPilot && (question.options().size() < 2
                        || question.options().stream().map(option ->
                                option.id().trim().toLowerCase(java.util.Locale.ROOT)).distinct().count()
                                != question.options().size())) {
                    throw new AiSchemaValidationException(
                            AiOutputContract.QUESTION_GENERATION,
                            AiSchemaValidationException.Reason.BUSINESS_RULE_VIOLATION);
                }
                yield content(
                        "QUESTION", AiTaskType.QUESTION_GENERATION, question.question(),
                        question, request.groundingMode(), metadata, true, false);
            }
            case ConceptConnectionV2Result connection -> content(
                    "CONCEPT_CONNECTION", AiTaskType.CONCEPT_CONNECTION, connection.relationship(),
                    connection, request.groundingMode(), metadata, true, false);
            case ContextualApplicationResult application -> {
                if (application.difficulty() != mapApplicationDifficulty(request.difficulty())) {
                    throw new AiSchemaValidationException(
                            AiOutputContract.CONTEXTUAL_APPLICATION,
                            AiSchemaValidationException.Reason.BUSINESS_RULE_VIOLATION);
                }
                yield content(
                        "CONTEXTUAL_APPLICATION", AiTaskType.CONTEXTUAL_APPLICATION,
                        application.scenario(), application, request.groundingMode(), metadata,
                        true, false);
            }
            default -> throw new IllegalArgumentException(
                    "unsupported AI result for learning activity materialization");
        };
    }

    private ValidatedContent identify(Request request, RagActivityEvidencePayload payload) {
        if (!deterministicPilot || images == null || request.actionType() != LearningActionType.RETRIEVE
                || request.constraints().retrievalActivityType() != RetrievalActivityType.IDENTIFICATION) {
            throw new IllegalArgumentException("Unsupported visual learning task");
        }
        var evidence = payload.evidencePackage();
        var visual = evidence.visuals().stream().filter(candidate -> "SUPPORTED".equals(candidate.interpretationStatus()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("No reliable figure for this objective"));
        var image = images.forIdentification(payload.scope(), evidence, visual.visualId(), request.targetDisplayName());
        var reference = payload.references().stream().filter(source -> visual.visualId().equals(source.visualAssetId()))
                .findFirst().orElseThrow(() -> new IllegalArgumentException("Missing authorized figure reference"));
        var input = new VisualIdentificationInput(request.objective(), request.targetDisplayName(),
                map(request.difficulty()), visual.visualId(), reference.sourceReferenceId());
        var task = new AiTaskRequest<>(AiTaskType.QUESTION_GENERATION, PromptId.VISUAL_IDENTIFICATION_V2.name(),
                learnerContext(request), input, evidence, evidence.groundingMode(), AiOutputContract.QUESTION_GENERATION);
        var options = executionPolicy.optionsFor(task.taskType());
        var validated = orchestrator.executeWithSourceImage(task, priority(task.taskType()), options.tokenBudget(),
                options.routingCandidates(), options.routingPreference(), image).join();
        if (!(validated.result() instanceof VisualIdentificationResult result) || !result.matches(input)
                || !result.sourceReferences().stream().allMatch(id -> image.linkedChunkIds().contains(UUID.fromString(id)))) {
            throw new AiSchemaValidationException(task.outputContract(), AiSchemaValidationException.Reason.BUSINESS_RULE_VIOLATION);
        }
        var cited = new LinkedHashSet<UUID>();
        cited.add(reference.sourceReferenceId());
        for (var chunkId : result.sourceReferences()) {
            var chunk = UUID.fromString(chunkId);
            var source = payload.references().stream().filter(candidate -> chunk.equals(candidate.chunkId()))
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("Missing authorized chunk reference"));
            cited.add(source.sourceReferenceId());
        }
        var stored = objectMapper.valueToTree(result).asObject();
        stored.put("figureApprovalId", image.approvalId().toString());
        return content("QUESTION", task.taskType(), result.question(), stored, request.groundingMode(),
                validated.executionMetadata(), true, false, cited);
    }

    private AiTaskRequest<?> aiRequest(Request request, EvidencePackage evidencePackage) {
        AiTaskType taskType;
        PromptId promptId;
        AiOutputContract outputContract;
        AiTaskContext taskContext;
        if (deterministicPilot && switch (request.actionType()) {
            case RETRIEVE, UNDERSTANDING_CHECK, CONNECT, APPLY -> true;
            default -> false;
        }) {
            return new AiTaskRequest<>(AiTaskType.QUESTION_GENERATION, PromptId.QUESTION_GENERATION_V2.name(),
                    learnerContext(request), new QuestionGenerationInput(questionObjective(request, true), request.targetDisplayName(),
                            ActivityType.MCQ, map(request.difficulty()), request.recentQuestionIntents(),
                            request.constraints().repetitionIntent() == LearningActivityIntent.STANDARD
                                    ? null : request.constraints().repetitionIntent().name()),
                    evidencePackage, GroundingMode.valueOf(request.groundingMode().name()),
                    AiOutputContract.QUESTION_GENERATION);
        }
        switch (request.actionType()) {
            case UNDERSTAND, HINT, PREREQUISITE_SUPPORT -> {
                taskType = AiTaskType.EXPLANATION;
                promptId = PromptId.EXPLANATION_V2;
                outputContract = AiOutputContract.EXPLANATION;
                taskContext = new ExplanationInput(
                        request.objective(), request.targetDisplayName(), explanationMode(request.actionType()));
            }
            case RETRIEVE, UNDERSTANDING_CHECK -> {
                taskType = AiTaskType.QUESTION_GENERATION;
                promptId = PromptId.QUESTION_GENERATION_V2;
                outputContract = AiOutputContract.QUESTION_GENERATION;
                taskContext = new QuestionGenerationInput(
                        questionObjective(request, request.constraints().retrievalActivityType() == RetrievalActivityType.MCQ),
                        request.targetDisplayName(),
                        map(request.constraints().retrievalActivityType()),
                        map(request.difficulty()),
                        request.recentQuestionIntents(),
                        request.constraints().repetitionIntent() == LearningActivityIntent.STANDARD
                                ? null
                                : request.constraints().repetitionIntent().name());
            }
            case CONNECT -> {
                taskType = AiTaskType.CONCEPT_CONNECTION;
                promptId = PromptId.CONCEPT_CONNECTION_V2;
                outputContract = AiOutputContract.CONCEPT_CONNECTION;
                taskContext = new ConceptConnectionInput(
                        request.targetDisplayName(), questionObjective(request, false), List.of());
            }
            case APPLY -> {
                taskType = AiTaskType.CONTEXTUAL_APPLICATION;
                promptId = PromptId.CONTEXTUAL_APPLICATION_V1;
                outputContract = AiOutputContract.CONTEXTUAL_APPLICATION;
                taskContext = new ContextualApplicationInput(
                        request.targetDisplayName(),
                        questionObjective(request, false),
                        map(request.constraints().applicationActivityLevel()));
            }
            default -> throw new IllegalArgumentException(
                    request.actionType() + " is not owned by P7-07 through P7-11 activity generation");
        }

        return new AiTaskRequest<>(
                taskType,
                promptId.name(),
                learnerContext(request),
                taskContext,
                evidencePackage,
                GroundingMode.valueOf(request.groundingMode().name()),
                outputContract);
    }

    private static String questionObjective(Request request, boolean multipleChoice) {
        String assessment = switch (request.actionType()) {
            case RETRIEVE -> "Ask the learner to recall essential knowledge needed for this objective.";
            case UNDERSTANDING_CHECK -> "Ask the learner to interpret, explain, or recognize a valid paraphrase of the concept.";
            case CONNECT -> "Ask the learner to analyze a meaningful relationship or mechanism connecting concepts.";
            case APPLY -> """
                    Ask the learner to apply knowledge in a short clinical scenario. At the assigned difficulty,
                    ask them to analyze findings or evaluate competing explanations when appropriate.
                    Use the assigned application level: %s.""".formatted(request.constraints().applicationActivityLevel());
            default -> throw new IllegalArgumentException("Action does not generate an assessment question");
        };
        String options = multipleChoice ? """
                 Use one defensibly best answer and plausible distractors reflecting common confusions.
                 Avoid cues from option position, length, wording, or grammar. Vary the correct option
                 position across generated questions. In the explanation, explain why the best answer
                 fits and address the reasoning behind the most plausible distractor.
                """ : " Explain the reasoning behind the expected answer in the feedback.";
        return request.objective() + "\nAssessment guidance (internal only, never reproduce in learner content): "
                + assessment + "\n" + options.strip();
    }

    private static EvidencePackage evidencePackage(ActivityEvidencePort.Evidence evidence) {
        if (!(evidence.payload() instanceof RagActivityEvidencePayload ragEvidence)) {
            throw new IllegalArgumentException(
                    "AI-backed activity requires a RAG-backed evidence payload");
        }
        return ragEvidence.evidencePackage();
    }

    private LearnerContext learnerContext(Request request) {
        return new LearnerContext(
                request.actionType().name(),
                "CURRENT_OBJECTIVE",
                request.difficulty() == null ? "MAINTAIN" : request.difficulty().name(),
                Map.of(),
                List.of());
    }

    private ValidatedContent content(
            String artifactType,
            AiTaskType taskType,
            String contentText,
            Object payload,
            StudyMissionGroundingMode groundingMode,
            ValidatedAiResult.ExecutionMetadata metadata,
            boolean reusable,
            boolean supplementalKnowledgeUsed) {
        return content(artifactType, taskType, contentText, payload, groundingMode, metadata, reusable,
                supplementalKnowledgeUsed, Set.of());
    }

    private ValidatedContent content(String artifactType, AiTaskType taskType, String contentText, Object payload,
            StudyMissionGroundingMode groundingMode, ValidatedAiResult.ExecutionMetadata metadata, boolean reusable,
            boolean supplementalKnowledgeUsed, Set<UUID> references) {
        return new ValidatedContent(
                artifactType,
                taskType.name(),
                contentText,
                serialize(payload),
                groundingMode.name(),
                classification(groundingMode, supplementalKnowledgeUsed),
                metadata.promptId(),
                metadata.promptVersion(),
                metadata.provider(),
                metadata.model(),
                metadata.modelVersion(),
                ValidationStatus.VALIDATED,
                reusable, references);
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JacksonException exception) {
            throw new IllegalStateException("validated AI result could not be serialized", exception);
        }
    }

    private static String classification(
            StudyMissionGroundingMode groundingMode, boolean supplementalKnowledgeUsed) {
        if (supplementalKnowledgeUsed || groundingMode == StudyMissionGroundingMode.GENERAL_KNOWLEDGE) {
            return "SUPPLEMENTAL_GENERATED";
        }
        return "SOURCE_GROUNDED_GENERATED";
    }

    private static ExplanationMode explanationMode(LearningActionType actionType) {
        return switch (actionType) {
            case HINT -> ExplanationMode.SIMPLE;
            case PREREQUISITE_SUPPORT -> ExplanationMode.PREREQUISITE;
            case UNDERSTAND -> ExplanationMode.STANDARD;
            default -> throw new IllegalArgumentException(actionType + " is not an explanation action");
        };
    }

    private static QuestionDifficulty map(LearningDifficulty difficulty) {
        Objects.requireNonNull(difficulty, "retrieval difficulty must not be null");
        return QuestionDifficulty.valueOf(difficulty.name());
    }

    private static AiRequestPriority priority(AiTaskType taskType) {
        return switch (taskType) {
            case EXPLANATION -> AiRequestPriority.INTERACTIVE_EXPLANATION;
            case QUESTION_GENERATION -> AiRequestPriority.INTERACTIVE_GENERATION;
            case CONCEPT_CONNECTION -> AiRequestPriority.INTERACTIVE_GENERATION;
            case CONTEXTUAL_APPLICATION -> AiRequestPriority.INTERACTIVE_GENERATION;
            default -> throw new IllegalArgumentException(taskType + " is not an activity-generation task");
        };
    }

    public static ActivityType map(RetrievalActivityType activityType) {
        Objects.requireNonNull(activityType, "retrievalActivityType must not be null");
        return switch (activityType) {
            case SHORT_ANSWER -> ActivityType.SHORT_ANSWER;
            case MCQ -> ActivityType.MCQ;
            case IDENTIFICATION -> ActivityType.IDENTIFICATION;
            case EXPLANATION -> ActivityType.EXPLANATION;
        };
    }

    public static ApplicationLevel map(ApplicationActivityLevel activityLevel) {
        Objects.requireNonNull(activityLevel, "applicationActivityLevel must not be null");
        return switch (activityLevel) {
            case DIRECT -> ApplicationLevel.DIRECT;
            case GUIDED -> ApplicationLevel.GUIDED;
            case MECHANISM_TO_FINDING -> ApplicationLevel.MECHANISM_TO_FINDING;
            case SHORT_CASE -> ApplicationLevel.SHORT_CASE;
        };
    }

    static ApplicationDifficulty mapApplicationDifficulty(LearningDifficulty difficulty) {
        Objects.requireNonNull(difficulty, "application difficulty must not be null");
        return switch (difficulty) {
            case FOUNDATIONAL -> ApplicationDifficulty.FOUNDATIONAL_APPLIED;
            case INTERMEDIATE, APPLIED -> ApplicationDifficulty.INTERMEDIATE_APPLIED;
        };
    }
}
