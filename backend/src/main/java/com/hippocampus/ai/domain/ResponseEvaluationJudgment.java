package com.hippocampus.ai.domain;

import java.util.List;

public record ResponseEvaluationJudgment(
        int expectedConceptIndex,
        String expectedConcept,
        List<String> studentClaims,
        boolean fullySupported,
        List<String> supportedComponents,
        List<String> missingComponents,
        List<String> demonstratedMisconceptions) {

    public ResponseEvaluationJudgment {
        expectedConcept = ContractChecks.requiredText(expectedConcept, "expectedConcept");
        studentClaims = ContractChecks.immutableList(studentClaims, "studentClaims");
        supportedComponents = ContractChecks.immutableList(supportedComponents, "supportedComponents");
        missingComponents = ContractChecks.immutableList(missingComponents, "missingComponents");
        demonstratedMisconceptions = ContractChecks.immutableList(
                demonstratedMisconceptions, "demonstratedMisconceptions");
    }
}
