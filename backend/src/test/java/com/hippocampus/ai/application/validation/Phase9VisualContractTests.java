package com.hippocampus.ai.application.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.ObjectMapper;

import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.application.provider.ProviderExecutionResult;
import com.hippocampus.ai.application.provider.ProviderUsage;
import com.hippocampus.ai.application.routing.ProviderId;
import com.hippocampus.ai.domain.*;
import com.hippocampus.ai.infrastructure.validation.JacksonAiStructuredOutputDecoder;

class Phase9VisualContractTests {
    private final AiOutputValidator validator = new AiOutputValidator(new JacksonAiStructuredOutputDecoder());
    private final ObjectMapper json = new ObjectMapper();
    private final VisualIdentificationInput input = new VisualIdentificationInput("Identify the valve", "Tricuspid valve",
            QuestionDifficulty.FOUNDATIONAL, UUID.randomUUID(), UUID.randomUUID());
    private final VisualIdentificationResult valid = new VisualIdentificationResult(input.learningObjective(), input.targetConcept(),
            input.difficulty(), input.visualId(), input.sourceReferenceId(), "Which valve is shown?",
            List.of(new QuestionOption("A", "Tricuspid valve"), new QuestionOption("B", "Mitral valve")), "A",
            "Tricuspid valve", "Three leaflets meet at the right atrioventricular opening.",
            List.of(UUID.randomUUID().toString()), List.of("Schematic atrial view."));

    @Test
    void acceptsIdentificationOfTheExpectedStructure() {
        assertThat(validate(json.writeValueAsString(valid)).result()).isEqualTo(valid);
    }

    @Test
    void allowsNeutralInstructionsAndAnAnswerInPostSubmissionFeedback() {
        var node = json.valueToTree(valid).deepCopy().asObject();
        node.put("question", "Select a structure that matches the leaflet pattern.");
        node.put("explanation", "The correct answer is A. The tricuspid valve has three leaflets.");
        assertThat(validate(json.writeValueAsString(node)).result()).isInstanceOf(VisualIdentificationResult.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"objective", "concept", "difficulty", "visual", "reference", "answer", "wrongStructure",
            "duplicateId", "duplicateLabel", "emptyCitations", "invalidCitation", "duplicateCitation"})
    void rejectsInvalidIdentificationBeforeGrading(String caseName) {
        var node = json.valueToTree(valid).deepCopy().asObject();
        switch (caseName) {
            case "objective" -> node.put("learningObjective", "A different objective");
            case "concept" -> node.put("concept", "Incisor");
            case "difficulty" -> node.put("difficulty", "INTERMEDIATE");
            case "visual" -> node.put("visualId", UUID.randomUUID().toString());
            case "reference" -> node.put("sourceReferenceId", UUID.randomUUID().toString());
            case "answer" -> node.put("correctOption", "C");
            case "wrongStructure" -> { node.put("correctOption", "B"); node.put("expectedAnswer", "Mitral valve"); }
            case "duplicateId" -> node.at("/options/1").asObject().put("id", "a");
            case "duplicateLabel" -> node.at("/options/1").asObject().put("text", "Tricuspid valve");
            case "emptyCitations" -> node.putArray("sourceReferences");
            case "invalidCitation" -> node.putArray("sourceReferences").add("unrecognized");
            case "duplicateCitation" -> node.get("sourceReferences").asArray().add(valid.sourceReferences().getFirst());
            default -> throw new AssertionError(caseName);
        }
        assertThatThrownBy(() -> validate(json.writeValueAsString(node))).isInstanceOf(AiSchemaValidationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"stem", "limitation", "optionHint", "markedDistractor", "answerKey"})
    void rejectsVisibleAnswerDisclosures(String field) {
        var node = json.valueToTree(valid).deepCopy().asObject();
        switch (field) {
            case "stem" -> node.put("question", "Where is the TRICUSPID-valve shown?");
            case "limitation" -> node.putArray("limitations").add("Only the tricuspid valve is illustrated.");
            case "optionHint" -> node.put("question", "Inspect the leaflets. Select option A.");
            case "markedDistractor" -> node.at("/options/1").asObject().put("text", "Mitral valve (correct)");
            case "answerKey" -> node.putArray("limitations").add("Answer: A.");
            default -> throw new AssertionError(field);
        }
        assertThatThrownBy(() -> validate(json.writeValueAsString(node))).isInstanceOf(AiSchemaValidationException.class);
    }

    private ValidatedAiResult<?> validate(String body) {
        return validator.validate(new ProviderExecutionResult(ProviderId.GEMINI, "offline", body,
                ProviderUsage.NONE, Duration.ZERO), AiOutputContract.QUESTION_GENERATION, input, PromptId.VISUAL_IDENTIFICATION_V1);
    }
}
