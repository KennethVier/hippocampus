package com.hippocampus.learning.infrastructure.persistence;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Repository;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.hippocampus.learning.port.ActivityResponseContractRepository;
import com.hippocampus.learning.port.GeneratedArtifactRepository;

@Repository
@Lazy
public class JsonActivityResponseContractRepository implements ActivityResponseContractRepository {

    private final GeneratedArtifactRepository artifacts;
    private final ObjectMapper objectMapper;

    public JsonActivityResponseContractRepository(
            GeneratedArtifactRepository artifacts,
            ObjectMapper objectMapper) {
        this.artifacts = Objects.requireNonNull(artifacts, "artifacts must not be null");
        this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    }

    @Override
    public Optional<ResponseContract> findValidatedForActivity(
            UUID activityId, UUID artifactId, UUID ownerId) {
        Objects.requireNonNull(activityId, "activityId must not be null");
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        if (artifactId == null) {
            return Optional.empty();
        }
        return artifacts.findById(artifactId)
                .filter(artifact -> ownerId.equals(artifact.userId()))
                .filter(artifact -> "VALIDATED".equals(artifact.validationStatus()))
                .flatMap(this::parse);
    }

    @Override
    public boolean isHistoricalPresentationOnly(
            UUID activityId, UUID artifactId, UUID ownerId) {
        Objects.requireNonNull(activityId, "activityId must not be null");
        Objects.requireNonNull(ownerId, "ownerId must not be null");
        if (artifactId == null) {
            return false;
        }
        return artifacts.findById(artifactId)
                .filter(artifact -> ownerId.equals(artifact.userId()))
                .filter(artifact -> "VALIDATED".equals(artifact.validationStatus()))
                .filter(artifact -> "CONCEPT_CONNECTION".equals(artifact.artifactType()))
                .filter(artifact -> "CONCEPT_CONNECTION".equals(artifact.taskType()))
                .filter(artifact -> "CONCEPT_CONNECTION_V1".equals(artifact.promptId()))
                .filter(artifact -> "1".equals(artifact.promptVersion()))
                .isPresent();
    }

    private Optional<ResponseContract> parse(GeneratedArtifactRepository.GeneratedArtifact artifact) {
        if (artifact.contentPayload() == null || artifact.contentPayload().isBlank()) {
            return Optional.empty();
        }
        if ("CONCEPT_CONNECTION".equals(artifact.artifactType())) {
            if (!"CONCEPT_CONNECTION".equals(artifact.taskType())
                    || !"CONCEPT_CONNECTION_V2".equals(artifact.promptId())
                    || !"2".equals(artifact.promptVersion())) {
                return Optional.empty();
            }
        }
        try {
            JsonNode root = objectMapper.readTree(artifact.contentPayload());
            String question = optionalText(root, "question");
            String expectedAnswer = optionalText(root, "expectedAnswer");
            if (question == null || expectedAnswer == null) {
                return Optional.empty();
            }
            List<String> expectedConcepts = textArray(root.path("expectedConcepts"));
            if (expectedConcepts.isEmpty()) {
                String concept = optionalText(root, "concept");
                if (concept != null) {
                    expectedConcepts = List.of(concept);
                } else {
                    expectedConcepts = connectionConcepts(root);
                    if ("CONCEPT_CONNECTION".equals(artifact.artifactType())
                            && expectedConcepts.isEmpty()) {
                        return Optional.empty();
                    }
                }
            }
            return Optional.of(new ResponseContract(
                    question,
                    expectedConcepts,
                    expectedAnswer,
                    optionalText(root, "correctOption"),
                    firstNonBlank(optionalText(root, "explanation"), expectedAnswer),
                    optionIds(root, ("VISUAL_IDENTIFICATION_V1".equals(artifact.promptId()) && "1".equals(artifact.promptVersion()) || "VISUAL_IDENTIFICATION_V2".equals(artifact.promptId()) && "2".equals(artifact.promptVersion())))));
        } catch (JacksonException invalidPayload) {
            return Optional.empty();
        }
    }

    private static List<String> optionIds(JsonNode root, boolean visual) {
        if ((!visual && !"MCQ".equals(optionalText(root, "activityType"))) || !root.path("options").isArray()) {
            return List.of();
        }
        List<String> ids = new ArrayList<>();
        for (JsonNode option : root.path("options")) {
            String id = optionalText(option, "id");
            if (id == null || ids.stream().anyMatch(existing -> existing.equalsIgnoreCase(id))) {
                return List.of();
            }
            ids.add(id);
        }
        return List.copyOf(ids);
    }

    private static List<String> connectionConcepts(JsonNode root) {
        String fromConcept = optionalText(root, "fromConcept");
        String toConcept = optionalText(root, "toConcept");
        return fromConcept != null && toConcept != null
                ? List.of(fromConcept, toConcept)
                : List.of();
    }

    private static List<String> textArray(JsonNode node) {
        if (!node.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        node.forEach(value -> {
            if (value.isString() && !value.stringValue().isBlank()) {
                values.add(value.stringValue());
            }
        });
        return List.copyOf(values);
    }

    private static String optionalText(JsonNode root, String field) {
        JsonNode value = root.path(field);
        return value.isString() && !value.stringValue().isBlank() ? value.stringValue() : null;
    }

    private static String firstNonBlank(String first, String second) {
        return first != null && !first.isBlank() ? first : second;
    }
}
