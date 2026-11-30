package com.hippocampus.ai.infrastructure.provider;

import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.Test;
import com.hippocampus.ai.application.prompt.PromptId;
import com.hippocampus.ai.domain.AiOutputContract;

class ProviderStructuredOutputSchemaTests {
    @Test
    void v9RequiresBinaryConceptSupportWithoutLegacyStatusOrModelAssignedGrade() {
        String schema = ProviderStructuredOutputSchema.geminiSchema(
                AiOutputContract.RESPONSE_EVALUATION, PromptId.RESPONSE_EVALUATION_V9);
        assertThat(schema).contains("\"fullySupported\"", "\"boolean\"", "\"studentClaims\"",
                "\"supportedComponents\"", "\"missingComponents\"", "\"demonstratedMisconceptions\"",
                "\"assessability\"", "\"required\"")
                .doesNotContain("\"status\"", "\"evaluation\"", "PARTIAL", "UNCERTAIN");
        assertThat(ProviderStructuredOutputSchema.geminiSchema(
                AiOutputContract.RESPONSE_EVALUATION, PromptId.RESPONSE_EVALUATION_V6))
                .contains("\"status\"", "PARTIAL");
    }
}
