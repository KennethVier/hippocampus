package com.hippocampus.ai.domain;

import java.text.Normalizer;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/** Version one of image-dependent identification with deterministic option-ID grading. */
public record VisualIdentificationResult(String learningObjective, String concept, QuestionDifficulty difficulty,
        UUID visualId, UUID sourceReferenceId, String question, List<QuestionOption> options,
        String correctOption, String expectedAnswer, String explanation, List<String> sourceReferences,
        List<String> limitations) {
    public static final String NEUTRAL_STEM = "Which structure is shown in the figure?";
    private static final java.util.Set<String> AV_VALVES = java.util.Set.of("Tricuspid valve", "Mitral valve");

    public boolean meetsV2Rules() {
        if (!NEUTRAL_STEM.equals(question) || !limitations.isEmpty()) return false;
        if (AV_VALVES.stream().noneMatch(concept::equalsIgnoreCase)) return true;
        return options.size() == 2 && options.stream().allMatch(option -> AV_VALVES.contains(option.text()));
    }

    private static final Pattern MARKED_OPTION = Pattern.compile("(?iu)[✓✔✅]|\\(\\s*(?:correct(?: answer)?|answer)\\s*\\)");

    public VisualIdentificationResult {
        Objects.requireNonNull(difficulty);
        Objects.requireNonNull(visualId);
        Objects.requireNonNull(sourceReferenceId);
        learningObjective = bounded(learningObjective, 2000);
        concept = bounded(concept, 500);
        question = bounded(question, 1600);
        explanation = bounded(explanation, 2400);
        expectedAnswer = bounded(expectedAnswer, 500);
        options = List.copyOf(options);
        sourceReferences = List.copyOf(sourceReferences);
        limitations = List.copyOf(limitations);
        if (options.size() < 2 || options.size() > 6 || sourceReferences.isEmpty()
                || sourceReferences.size() > 8 || limitations.size() > 6) {
            throw new IllegalArgumentException("Visual identification exceeds contract bounds");
        }
        if (sourceReferences.stream().map(UUID::fromString).distinct().count() != sourceReferences.size()) {
            throw new IllegalArgumentException("Identification citations must be unique");
        }
        limitations.forEach(value -> bounded(value, 400));
        var ids = new HashSet<String>();
        var labels = new HashSet<String>();
        String answer = null;
        for (var option : options) {
            if (!option.id().matches("[A-Za-z0-9_-]{1,16}")
                    || !ids.add(option.id().toLowerCase(Locale.ROOT))
                    || !labels.add(bounded(option.text(), 500).strip().toLowerCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Invalid identification options");
            }
            if (option.id().equals(correctOption)) {
                answer = option.text();
            }
        }
        if (!expectedAnswer.equals(answer) || !concept.strip().equalsIgnoreCase(expectedAnswer.strip())) {
            throw new IllegalArgumentException("Identification requires one consistent answer");
        }
        String target = normalizedWords(expectedAnswer);
        String optionId = Pattern.quote(correctOption);
        Pattern answerCue = Pattern.compile("(?iu)\\b(?:(?:answer|solution)(?:\\s+key)?\\s*(?:is\\s+|[:=]\\s*)"
                + "(?:option\\s+)?" + optionId + "(?=\\s*(?:[.!?,;)]|$))|(?:choose|select|pick)\\s+(?:option|choice)\\s+"
                + optionId + "\\b|(?:option\\s+|choice\\s+)?" + optionId + "\\s+is\\s+(?:the\\s+)?correct\\b|"
                + "correct\\s+(?:answer|choice|option)\\s*(?:is\\b|[:=]))");
        if (disclosesAnswer(question, target, answerCue)
                || limitations.stream().anyMatch(text -> disclosesAnswer(text, target, answerCue))
                || options.stream().anyMatch(option -> answerCue.matcher(option.text()).find()
                        || MARKED_OPTION.matcher(option.text()).find())) {
            throw new IllegalArgumentException("Identification content discloses the answer");
        }
    }

    private static boolean disclosesAnswer(String text, String target, Pattern answerCue) {
        String words = normalizedWords(text);
        return (" " + words + " ").contains(" " + target + " ") || answerCue.matcher(text).find();
    }

    private static String normalizedWords(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{M}\\p{N}]+", " ").strip();
    }

    public boolean matches(VisualIdentificationInput input) {
        return visualId.equals(input.visualId()) && sourceReferenceId.equals(input.sourceReferenceId())
                && concept.equals(input.targetConcept()) && learningObjective.equals(input.learningObjective())
                && difficulty == input.difficulty();
    }

    private static String bounded(String value, int maximum) {
        if (value == null || value.isBlank() || value.length() > maximum) {
            throw new IllegalArgumentException("Invalid visual identification text");
        }
        return value;
    }
}
