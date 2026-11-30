package com.hippocampus.ai.application.validation;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;

import com.hippocampus.ai.domain.Evaluation;
import com.hippocampus.ai.domain.EvaluationCertainty;
import com.hippocampus.ai.domain.ResponseEvaluationAssessability;
import com.hippocampus.ai.domain.ResponseEvaluationInput;
import com.hippocampus.ai.domain.ResponseEvaluationJudgment;
import com.hippocampus.ai.domain.ResponseEvaluationResult;
import com.hippocampus.ai.domain.ResponseEvaluationV4Result;

public final class ResponseEvaluationAggregator {
    public ResponseEvaluationResult aggregate(ResponseEvaluationInput input, ResponseEvaluationV4Result assessment) {
        Objects.requireNonNull(input, "input must not be null");
        Objects.requireNonNull(assessment, "assessment must not be null");
        var judgments = assessment.judgments().stream()
                .sorted(java.util.Comparator.comparingInt(ResponseEvaluationJudgment::expectedConceptIndex)).toList();
        if (input.expectedConcepts().isEmpty() || judgments.size() != input.expectedConcepts().size()) {
            throw failure(ResponseEvaluationAggregationFailureReason.INCOMPLETE_COVERAGE);
        }
        var indexes = new HashSet<Integer>();
        for (var judgment : judgments) {
            int index = judgment.expectedConceptIndex();
            if (index < 0 || index >= input.expectedConcepts().size()) {
                throw failure(ResponseEvaluationAggregationFailureReason.OUT_OF_RANGE_CONCEPT_INDEX);
            }
            if (!indexes.add(index)) {
                throw failure(ResponseEvaluationAggregationFailureReason.DUPLICATE_CONCEPT_INDEX);
            }
            validateJudgment(judgment);
        }
        boolean evaluable = assessment.assessability() == ResponseEvaluationAssessability.EVALUABLE;
        if (containsBlank(assessment.limitations()) || (!evaluable && (assessment.limitations().isEmpty()
                || judgments.stream().anyMatch(j -> j.fullySupported() || !j.supportedComponents().isEmpty()
                        || !j.demonstratedMisconceptions().isEmpty())))) {
            throw failure(ResponseEvaluationAggregationFailureReason.INVALID_ASSESSABILITY_SHAPE);
        }
        if (!evaluable) {
            // Valid uncertainty is not a schema defect and must never be repaired into a grade.
            throw new ResponseEvaluationUnavailableException(assessment.assessability());
        }
        var correct = new LinkedHashSet<String>();
        var missing = new LinkedHashSet<String>();
        var misconceptions = new LinkedHashSet<String>();
        for (var judgment : judgments) {
            correct.addAll(judgment.supportedComponents());
            misconceptions.addAll(judgment.demonstratedMisconceptions());
            if (!judgment.fullySupported()) {
                if (judgment.missingComponents().isEmpty()) {
                    missing.add(input.expectedConcepts().get(judgment.expectedConceptIndex()));
                } else {
                    missing.addAll(judgment.missingComponents());
                }
            }
        }
        return new ResponseEvaluationResult(
                judgments.stream().allMatch(ResponseEvaluationJudgment::fullySupported)
                        ? Evaluation.CORRECT : Evaluation.INCORRECT,
                List.copyOf(correct), List.copyOf(missing), List.copyOf(misconceptions),
                assessment.feedback(), EvaluationCertainty.SUFFICIENT, assessment.recommendedAction(),
                assessment.sourceReferences(), assessment.limitations());
    }

    private static void validateJudgment(ResponseEvaluationJudgment judgment) {
        boolean claims = !judgment.studentClaims().isEmpty();
        boolean support = !judgment.supportedComponents().isEmpty();
        boolean gaps = !judgment.missingComponents().isEmpty();
        boolean errors = !judgment.demonstratedMisconceptions().isEmpty();
        if (containsBlank(judgment.studentClaims()) || containsBlank(judgment.supportedComponents())
                || containsBlank(judgment.missingComponents()) || containsBlank(judgment.demonstratedMisconceptions())
                || ((support || errors) && !claims)
                || (judgment.fullySupported() ? !claims || !support || gaps || errors : support && !gaps && !errors)) {
            throw failure(judgment.fullySupported()
                    ? ResponseEvaluationAggregationFailureReason.INVALID_SUPPORTED_SHAPE
                    : ResponseEvaluationAggregationFailureReason.INVALID_UNSUPPORTED_SHAPE);
        }
    }

    private static boolean containsBlank(List<String> values) {
        return values.stream().anyMatch(String::isBlank);
    }

    private static ResponseEvaluationAggregationException failure(ResponseEvaluationAggregationFailureReason reason) {
        return new ResponseEvaluationAggregationException(reason);
    }
}
