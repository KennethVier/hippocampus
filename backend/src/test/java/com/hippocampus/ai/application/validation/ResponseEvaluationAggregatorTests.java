package com.hippocampus.ai.application.validation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.hippocampus.ai.domain.*;

class ResponseEvaluationAggregatorTests {
    private final ResponseEvaluationAggregator aggregator = new ResponseEvaluationAggregator();
    private static final ResponseEvaluationInput INPUT = new ResponseEvaluationInput(
            "Why wrist drop?", List.of("Radial supply and loss of extension"), "Denervation prevents extension", "Learner response");

    @Test
    void completeEquivalentMeaningIsCorrect() {
        var result = aggregate(judgment(true, List.of("The muscles lifting the hand lose radial input"),
                List.of("Radial input enables wrist extension"), List.of(), List.of()));
        assertThat(result.evaluation()).isEqualTo(Evaluation.CORRECT);
        assertThat(result.missingConcepts()).isEmpty();
        assertThat(result.misconceptions()).isEmpty();
    }

    @Test
    void incompleteKnowledgeKeepsIndependentSupportWithoutPartialGrade() {
        var result = aggregate(judgment(false, List.of("It denervates wrist extensors"),
                List.of("Extensor denervation"), List.of("Loss of extension produces wrist drop"), List.of()));
        assertThat(result.evaluation()).isEqualTo(Evaluation.INCORRECT);
        assertThat(result.correctConcepts()).containsExactly("Extensor denervation");
        assertThat(result.missingConcepts()).containsExactly("Loss of extension produces wrist drop");
        assertThat(result.misconceptions()).isEmpty();
    }

    @Test
    void wrongMechanismAndWrongAnatomyRetainOnlyIndependentKnowledge() {
        for (String error : List.of("Injury activates flexors over normal extensors", "Median nerve supplies wrist extensors")) {
            var result = aggregate(judgment(false, List.of(error, "Loss of extension produces wrist drop"),
                    List.of("Loss of extension produces wrist drop"), List.of("Correct radial nerve mechanism"), List.of(error)));
            assertThat(result.evaluation()).isEqualTo(Evaluation.INCORRECT);
            assertThat(result.correctConcepts()).containsExactly("Loss of extension produces wrist drop");
            assertThat(result.misconceptions()).containsExactly(error);
        }
    }

    @Test
    void missingKnowledgeUsesCanonicalIdentityWithoutInventingMisconceptions() {
        var result = aggregate(judgment(false, List.of(), List.of(), List.of(), List.of()));
        assertThat(result.missingConcepts()).containsExactly(INPUT.expectedConcepts().getFirst());
        assertThat(result.correctConcepts()).isEmpty();
        assertThat(result.misconceptions()).isEmpty();
    }

    @Test
    void rejectsIncompleteDuplicateAndOutOfRangeCoverage() {
        assertFailure(assessment(List.of(), ResponseEvaluationAssessability.EVALUABLE, List.of()),
                ResponseEvaluationAggregationFailureReason.INCOMPLETE_COVERAGE);
        var two = new ResponseEvaluationInput("Question", List.of("One", "Two"), "Answer", "Response");
        var missing = judgment(false, List.of(), List.of(), List.of(), List.of());
        assertThatThrownBy(() -> aggregator.aggregate(two, assessment(List.of(missing, missing),
                ResponseEvaluationAssessability.EVALUABLE, List.of())))
                .isInstanceOfSatisfying(ResponseEvaluationAggregationException.class,
                        ex -> assertThat(ex.reason()).isEqualTo(ResponseEvaluationAggregationFailureReason.DUPLICATE_CONCEPT_INDEX));
        var outside = new ResponseEvaluationJudgment(-1, "Echo", List.of(), false, List.of(), List.of(), List.of());
        assertFailure(assessment(List.of(outside), ResponseEvaluationAssessability.EVALUABLE, List.of()),
                ResponseEvaluationAggregationFailureReason.OUT_OF_RANGE_CONCEPT_INDEX);
    }

    @Test
    void rejectsUnsupportedClaimsAndFabricatedMisconceptions() {
        for (var judgment : List.of(
                judgment(false, List.of(), List.of("Borrowed knowledge"), List.of("Gap"), List.of()),
                judgment(false, List.of(), List.of(), List.of(), List.of("Invented error")),
                judgment(false, List.of("Claim"), List.of("Support"), List.of(), List.of()))) {
            assertFailure(assessment(List.of(judgment), ResponseEvaluationAssessability.EVALUABLE, List.of()),
                    ResponseEvaluationAggregationFailureReason.INVALID_UNSUPPORTED_SHAPE);
        }
    }

    @Test
    void supportedRequirementsCannotContainGapsOrErrors() {
        for (var judgment : List.of(
                judgment(true, List.of("Claim"), List.of("Support"), List.of("Gap"), List.of()),
                judgment(true, List.of("Claim"), List.of("Support"), List.of(), List.of("Wrong mechanism")),
                judgment(true, List.of(), List.of(), List.of(), List.of()))) {
            assertFailure(assessment(List.of(judgment), ResponseEvaluationAssessability.EVALUABLE, List.of()),
                    ResponseEvaluationAggregationFailureReason.INVALID_SUPPORTED_SHAPE);
        }
    }

    @Test
    void rejectsBlankEvidenceInEveryField() {
        for (int field = 0; field < 4; field++) {
            var claims = field == 0 ? List.of(" ") : List.of("Claim");
            var support = field == 1 ? List.of(" ") : List.<String>of();
            var gaps = field == 2 ? List.of(" ") : List.of("Gap");
            var errors = field == 3 ? List.of(" ") : List.<String>of();
            assertFailure(assessment(List.of(judgment(false, claims, support, gaps, errors)),
                    ResponseEvaluationAssessability.EVALUABLE, List.of()),
                    ResponseEvaluationAggregationFailureReason.INVALID_UNSUPPORTED_SHAPE);
        }
    }

    @Test
    void validUnassessabilityIsOperationalAndNotRepairableSchemaFailure() {
        for (var reason : List.of(ResponseEvaluationAssessability.AMBIGUOUS_RESPONSE,
                ResponseEvaluationAssessability.INSUFFICIENT_EXPECTED_EVIDENCE)) {
            assertThatThrownBy(() -> aggregator.aggregate(INPUT, assessment(
                    List.of(judgment(false, List.of(), List.of(), List.of(), List.of())), reason, List.of("Cannot assess safely"))))
                    .isInstanceOfSatisfying(ResponseEvaluationUnavailableException.class,
                            ex -> assertThat(ex.reason()).isEqualTo(reason))
                    .isNotInstanceOf(AiSchemaValidationException.class);
        }
    }

    @Test
    void rejectsUnassessabilityWithoutLimitationsOrWithAssertedSupport() {
        assertFailure(assessment(List.of(judgment(false, List.of(), List.of(), List.of(), List.of())),
                ResponseEvaluationAssessability.AMBIGUOUS_RESPONSE, List.of()),
                ResponseEvaluationAggregationFailureReason.INVALID_ASSESSABILITY_SHAPE);
        assertFailure(assessment(List.of(judgment(true, List.of("Claim"), List.of("Support"), List.of(), List.of())),
                ResponseEvaluationAssessability.AMBIGUOUS_RESPONSE, List.of("Ambiguous")),
                ResponseEvaluationAggregationFailureReason.INVALID_ASSESSABILITY_SHAPE);
    }

    private ResponseEvaluationResult aggregate(ResponseEvaluationJudgment judgment) {
        return aggregator.aggregate(INPUT, assessment(List.of(judgment), ResponseEvaluationAssessability.EVALUABLE, List.of()));
    }
    private static ResponseEvaluationJudgment judgment(boolean supported, List<String> claims, List<String> support,
            List<String> missing, List<String> errors) {
        return new ResponseEvaluationJudgment(0, "Provider echo", claims, supported, support, missing, errors);
    }
    private static ResponseEvaluationV4Result assessment(List<ResponseEvaluationJudgment> judgments,
            ResponseEvaluationAssessability assessability, List<String> limitations) {
        return new ResponseEvaluationV4Result(judgments, assessability, "Corrective feedback",
                RecommendedAction.RETRY, List.of(), limitations);
    }
    private void assertFailure(ResponseEvaluationV4Result assessment, ResponseEvaluationAggregationFailureReason reason) {
        assertThatThrownBy(() -> aggregator.aggregate(INPUT, assessment))
                .isInstanceOfSatisfying(ResponseEvaluationAggregationException.class,
                        ex -> assertThat(ex.reason()).isEqualTo(reason));
    }
}
