package com.hippocampus.learning.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ActivityResponseContractRepository {

    Optional<ResponseContract> findValidatedForActivity(UUID activityId, UUID artifactId, UUID ownerId);

    default boolean isHistoricalPresentationOnly(
            UUID activityId, UUID artifactId, UUID ownerId) {
        return false;
    }

    record ResponseContract(
            String question,
            List<String> expectedConcepts,
            String expectedAnswer,
            String correctOption,
            String feedback,
            List<String> optionIds) {

        public ResponseContract(String question, List<String> expectedConcepts,
                String expectedAnswer, String correctOption, String feedback) {
            this(question, expectedConcepts, expectedAnswer, correctOption, feedback, List.of());
        }

        public ResponseContract {
            expectedConcepts = expectedConcepts == null ? List.of() : List.copyOf(expectedConcepts);
            optionIds = List.copyOf(optionIds);
        }

        public boolean supportsDeterministicEvaluation() {
            return correctOption != null && !correctOption.isBlank();
        }

        public boolean acceptsPilotSelection(String selectedOption) {
            return supportsDeterministicEvaluation() && optionIds.size() >= 2
                    && optionIds.contains(correctOption) && optionIds.contains(selectedOption);
        }
    }
}
