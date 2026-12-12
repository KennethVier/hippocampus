package com.hippocampus.bootstrap;

import com.hippocampus.ai.domain.VisualIdentificationResult;

import java.util.Objects;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Component;

import com.hippocampus.ai.domain.ConceptConnectionResult;
import com.hippocampus.ai.domain.ConceptConnectionV2Result;
import com.hippocampus.ai.domain.ContextualApplicationResult;
import com.hippocampus.ai.domain.ExplanationResult;
import com.hippocampus.ai.domain.QuestionGenerationResult;
import com.hippocampus.learning.domain.LearningActivityType;
import com.hippocampus.learning.port.GeneratedActivityContentDecoder;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

@Component
@Lazy
public final class JacksonGeneratedActivityContentDecoder
        implements GeneratedActivityContentDecoder {

    private final ObjectMapper objectMapper;

    public JacksonGeneratedActivityContentDecoder(ObjectMapper objectMapper) {
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    public DecodedContent decode(
            LearningActivityType activityType,
            String artifactType,
            String taskType,
            String promptId,
            String promptVersion,
            String contentPayload) {
        Objects.requireNonNull(activityType, "activityType must not be null");
        if (contentPayload == null || contentPayload.isBlank()) {
            throw new IllegalArgumentException("validated generated activity payload is missing");
        }
        try {
            if ((activityType == LearningActivityType.CONNECT || activityType == LearningActivityType.APPLY)
                    && "QUESTION".equals(artifactType) && "QUESTION_GENERATION".equals(taskType)
                    && "QUESTION_GENERATION_V2".equals(promptId) && "2".equals(promptVersion)) {
                QuestionGenerationResult value = objectMapper.readValue(contentPayload, QuestionGenerationResult.class);
                if (value.activityType() != com.hippocampus.ai.domain.ActivityType.MCQ) {
                    throw new IllegalArgumentException("stage requires a multiple-choice question");
                }
                return retrieval(value);
            }
            return switch (activityType) {
                case UNDERSTAND -> {
                    requireContract(artifactType, taskType, "EXPLANATION", "EXPLANATION");
                    ExplanationResult value = objectMapper.readValue(
                            contentPayload, ExplanationResult.class);
                    yield new Explanation(
                            value.concept(), value.explanation(), value.keyPoints(), value.limitations());
                }
                case RETRIEVE -> {
                    requireContract(artifactType, taskType, "QUESTION", "QUESTION_GENERATION");
                    QuestionGenerationResult value = objectMapper.readValue(
                            contentPayload, QuestionGenerationResult.class);
                    yield retrieval(value);
                }
                case CONNECT -> {
                    requireContract(artifactType, taskType, "CONCEPT_CONNECTION", "CONCEPT_CONNECTION");
                    if ("CONCEPT_CONNECTION_V1".equals(promptId) && "1".equals(promptVersion)) {
                        ConceptConnectionResult value = objectMapper.readValue(
                                contentPayload, ConceptConnectionResult.class);
                        yield new Connection(
                                value.fromConcept(), value.toConcept(), value.relationshipType(),
                                value.relationship(), value.whyItMatters(), null,
                                value.limitations());
                    }
                    if ("CONCEPT_CONNECTION_V2".equals(promptId) && "2".equals(promptVersion)) {
                        ConceptConnectionV2Result value = objectMapper.readValue(
                                contentPayload, ConceptConnectionV2Result.class);
                        yield new Connection(
                                value.fromConcept(), value.toConcept(), value.relationshipType(),
                                value.relationship(), value.whyItMatters(), value.question(),
                                value.limitations());
                    }
                    throw new IllegalArgumentException(
                            "generated concept connection has an unsupported prompt contract");
                }
                case APPLY -> {
                    requireContract(
                            artifactType, taskType, "CONTEXTUAL_APPLICATION", "CONTEXTUAL_APPLICATION");
                    ContextualApplicationResult value = objectMapper.readValue(
                            contentPayload, ContextualApplicationResult.class);
                    yield new Application(
                            value.scenario(), value.question(), value.targetConcept(),
                            value.difficulty().name(), value.limitations());
                }
                case VISUAL -> {
                    requireContract(artifactType, taskType, "QUESTION", "QUESTION_GENERATION");
                    if (!("VISUAL_IDENTIFICATION_V1".equals(promptId) && "1".equals(promptVersion) || "VISUAL_IDENTIFICATION_V2".equals(promptId) && "2".equals(promptVersion))) {
                        throw new IllegalArgumentException("Unsupported visual identification contract");
                    }
                    var stored = objectMapper.readTree(contentPayload).asObject();
                    stored.remove("figureApprovalId");
                    var value = objectMapper.treeToValue(stored, VisualIdentificationResult.class);
                    yield new Visual(value.sourceReferenceId(), value.question(),
                            value.options().stream().map(option -> new Option(option.id(), option.text())).toList(),
                            value.limitations());
                }
                case FEEDBACK, REFLECT -> throw new IllegalArgumentException(
                        "generated payload is not supported for " + activityType);
            };
        } catch (JacksonException invalidPayload) {
            throw new IllegalArgumentException("validated generated activity payload is malformed", invalidPayload);
        }
    }

    private static Retrieval retrieval(QuestionGenerationResult value) {
        return new Retrieval(value.activityType().name(), value.concept(), value.question(),
                value.options().stream().map(option -> new Option(option.id(), option.text())).toList(),
                value.difficulty().name(), value.limitations());
    }

    private static void requireContract(
            String artifactType,
            String taskType,
            String expectedArtifactType,
            String expectedTaskType) {
        if (!expectedArtifactType.equals(artifactType) || !expectedTaskType.equals(taskType)) {
            throw new IllegalArgumentException("generated artifact contract does not match activity type");
        }
    }
}
