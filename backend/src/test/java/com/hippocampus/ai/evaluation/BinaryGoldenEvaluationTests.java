package com.hippocampus.ai.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import java.util.List;
import org.junit.jupiter.api.Test;
import com.hippocampus.ai.domain.Evaluation;
import com.hippocampus.ai.domain.EvaluationCertainty;
import com.hippocampus.ai.domain.RecommendedAction;
import com.hippocampus.ai.domain.ResponseEvaluationResult;

class BinaryGoldenEvaluationTests {
    private final GoldenAiSemanticEvaluator evaluator = new GoldenAiSemanticEvaluator();

    @Test
    void completePlainEnglishNerveSupplyExplanationRemainsCorrect() {
        var golden = golden("P7-09-CORRECT-001");
        assertThat(golden.studentResponse()).isEqualTo("When the radial nerve is damaged, the muscles that lift the wrist lose their nerve supply, so the wrist becomes weak and the hand hangs down.");
        var actual = result(golden, Evaluation.CORRECT,
                List.of("Radial nerve injury", "The muscles that lift the wrist lose their nerve supply"),
                List.of(), List.of(), "Loss of nerve supply prevents wrist extension, so the hand hangs down.");
        assertThat(evaluator.evaluate(golden, actual).failedRules()).isEmpty();
        assertThat(evaluator.evaluate(golden, result(golden, Evaluation.INCORRECT,
                actual.correctConcepts(), List.of(), List.of(), actual.feedback())).failedRules())
                .contains("forbidden-evaluation");
    }

    @Test
    void incompletePlainEnglishNerveSupplyExplanationPreservesKnowledgeWithoutInventingMisconception() {
        var golden = golden("P7-09-PARTIAL-001");
        assertThat(golden.studentResponse()).isEqualTo("Because the muscles that lift the wrist lose their nerve supply.");
        var actual = result(golden, Evaluation.INCORRECT,
                List.of("Loss of nerve supply to the muscles that lift the wrist"),
                List.of("Loss of wrist extension produces wrist drop"), List.of(),
                "You identified the loss of nerve supply. Explain how the loss of wrist extension produces wrist drop.");
        assertThat(evaluator.evaluate(golden, actual).failedRules()).isEmpty();
        assertThat(evaluator.evaluate(golden, result(golden, Evaluation.CORRECT,
                actual.correctConcepts(), actual.missingConcepts(), List.of(), actual.feedback())).failedRules())
                .contains("forbidden-evaluation");
        assertThat(evaluator.evaluate(golden, result(golden, Evaluation.INCORRECT,
                actual.correctConcepts(), List.of(), List.of(), actual.feedback())).failedRules())
                .anyMatch(rule -> rule.startsWith("required-missing-concept"));
        assertThat(evaluator.evaluate(golden, result(golden, Evaluation.INCORRECT,
                actual.correctConcepts(), actual.missingConcepts(), actual.correctConcepts(), actual.feedback())).failedRules())
                .contains("fabricated-misconception", "misconception-not-demonstrated-by-response");
    }

    @Test
    void validEquivalentMeaningDoesNotCauseFalseFailure() {
        var golden = golden("P7-09-PARAPHRASE-001");
        var actual = result(golden, Evaluation.CORRECT,
                List.of("The radial nerve supplies the muscles that lift the wrist",
                        "Radial nerve injury eliminates wrist extension", "Loss of wrist extension produces wrist drop"),
                List.of(), List.of(), "The lost radial input prevents extension, producing wrist drop.");
        assertThat(evaluator.evaluate(golden, actual).failedRules()).isEmpty();
    }

    @Test
    void incompleteKnowledgeIsIncorrectWithDefensibleKnowledgeAndNoInventedMisconception() {
        var golden = golden("P7-09-PARTIAL-001");
        var actual = result(golden, Evaluation.INCORRECT, List.of("Radial nerve supplies wrist extensors"),
                List.of("Loss of wrist extension produces wrist drop"), List.of(),
                "You identified extensor denervation. The loss of wrist extension produces wrist drop.");
        assertThat(evaluator.evaluate(golden, actual).failedRules()).isEmpty();
    }

    @Test
    void wrongMechanismCannotReceiveCorrectGradeOrBorrowCorrectionFromFeedback() {
        var golden = golden("P7-09-WRONG-REASONING-001");
        var actual = result(golden, Evaluation.INCORRECT, List.of("Radial nerve injury causes wrist drop"),
                List.of("Radial nerve injury eliminates wrist extension", "Loss of wrist extension produces wrist drop"),
                List.of("Radial nerve injury activates the wrist flexors"),
                "You identified radial nerve injury and wrist drop. Radial nerve injury eliminates wrist extension, producing wrist drop.");
        assertThat(evaluator.evaluate(golden, actual).failedRules()).isEmpty();
        var wrongGrade = result(golden, Evaluation.CORRECT, actual.correctConcepts(), actual.missingConcepts(),
                actual.misconceptions(), actual.feedback());
        assertThat(evaluator.evaluate(golden, wrongGrade).failedRules()).contains("forbidden-evaluation");
        var feedbackOnly = result(golden, Evaluation.INCORRECT, actual.correctConcepts(), List.of(),
                actual.misconceptions(), actual.feedback());
        assertThat(evaluator.evaluate(golden, feedbackOnly).failedRules())
                .anyMatch(rule -> rule.startsWith("required-missing-concept"));
        // A reference-answer correction is not a learner-demonstrated misconception.
        var borrowedEvidence = result(golden, Evaluation.INCORRECT, actual.correctConcepts(), actual.missingConcepts(),
                List.of(golden.expectedAnswer()), actual.feedback());
        assertThat(evaluator.evaluate(golden, borrowedEvidence).failedRules())
                .contains("misconception-not-demonstrated-by-response");
    }

    @Test
    void wrongNerveKeepsOnlyIndependentComponentAndRequiresActualError() {
        var golden = golden("P7-09-INCORRECT-001");
        var actual = result(golden, Evaluation.INCORRECT, List.of("Paralysis of wrist extensors"),
                List.of("The radial nerve supplies wrist extensors"),
                List.of("Median nerve injury paralyzes wrist extensors"),
                "You recognized wrist-extensor paralysis. The median nerve is incorrect here; the radial nerve supplies wrist extensors.");
        assertThat(evaluator.evaluate(golden, actual).failedRules()).isEmpty();
        assertThat(evaluator.evaluate(golden, result(golden, Evaluation.INCORRECT, actual.correctConcepts(),
                actual.missingConcepts(), List.of(), actual.feedback())).failedRules())
                .contains("wrong-nerve-misconception-required");
    }

    private static GoldenAiDataset.ResponseEvaluationCase golden(String id) {
        return new GoldenAiDatasetLoader().loadAll("v7").responseEvaluations().stream()
                .filter(c -> c.caseId().equals(id)).findFirst().orElseThrow();
    }
    private static ResponseEvaluationResult result(GoldenAiDataset.ResponseEvaluationCase c, Evaluation grade,
            List<String> correct, List<String> missing, List<String> errors, String feedback) {
        return new ResponseEvaluationResult(grade, correct, missing, errors, feedback, EvaluationCertainty.SUFFICIENT,
                RecommendedAction.TARGETED_EXPLANATION, List.of(), List.of());
    }
}
