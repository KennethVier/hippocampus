package com.hippocampus.ai.application.validation;

import com.hippocampus.ai.domain.ResponseEvaluationAssessability;

/** An operational failure, deliberately distinct from repairable schema validation. */
public final class ResponseEvaluationUnavailableException extends RuntimeException {
    private final ResponseEvaluationAssessability reason;

    public ResponseEvaluationUnavailableException(ResponseEvaluationAssessability reason) {
        super("The response cannot be assessed safely: " + reason);
        this.reason = reason;
    }

    public ResponseEvaluationAssessability reason() {
        return reason;
    }
}
