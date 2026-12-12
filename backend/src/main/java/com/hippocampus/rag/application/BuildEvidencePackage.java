package com.hippocampus.rag.application;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;

import com.hippocampus.rag.domain.EvidenceChunk;
import com.hippocampus.rag.domain.EvidenceLimitation;
import com.hippocampus.rag.domain.EvidenceLimitationCode;
import com.hippocampus.rag.domain.EvidencePackage;
import com.hippocampus.rag.domain.EvidencePackageBudget;
import com.hippocampus.rag.domain.EvidenceReferenceKind;
import com.hippocampus.rag.domain.EvidenceSourceReference;
import com.hippocampus.rag.domain.EvidenceVisual;
import com.hippocampus.rag.domain.RetrievalDiagnostics;
import com.hippocampus.rag.domain.RetrievalQuality;
import com.hippocampus.rag.domain.RetrievalScope;
import com.hippocampus.rag.port.EvidenceVisualRepository;
import com.hippocampus.rag.port.EvidenceVisualSource;

public final class BuildEvidencePackage {
    private static final Pattern CONCEPT_TOKEN = Pattern.compile("\\p{L}[\\p{L}\\p{M}\\p{N}]+");
    private static final Pattern ANCHOR_TOKEN = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}]*");
    private static final Set<String> GENERIC_TERMS = Set.of(
            "all", "an", "and", "are", "as", "at", "be", "by", "for", "from", "in", "is", "it",
            "of", "on", "or", "that", "the", "their", "this", "to", "using", "what", "where",
            "which", "with", "about", "can", "could", "does", "how", "will", "would", "show", "find",
            "identify", "describe", "explain", "compare", "label", "labels", "review", "study",
            "source", "page", "section", "figure", "figures", "fig", "image", "images", "diagram",
            "diagrams", "illustration", "illustrations", "visual", "visuals", "anatomy", "anatomical",
            "structure", "structures");
    private static final Set<String> BROAD_ANATOMY_TERMS = Set.of(
            "nerve", "nerves", "muscle", "muscles", "artery", "arteries", "vein", "veins", "bone", "bones");

    private static final Set<String> GENERIC_ANCHOR_TERMS = Set.of(
            "cord", "cords", "branch", "branches", "injury", "injuries", "function", "functions",
            "distribution", "course", "clinical", "overview", "region", "regions", "extension", "flexion");
    private static final Set<String> ANATOMICAL_QUALIFIERS = Set.of(
            "anterior", "posterior", "medial", "lateral", "superior", "inferior", "proximal", "distal",
            "dorsal", "ventral", "upper", "lower", "left", "right");

    private final EvidenceVisualRepository visuals;

    public BuildEvidencePackage(EvidenceVisualRepository visuals) {
        this.visuals = Objects.requireNonNull(visuals);
    }

    public EvidencePackage execute(Command command) {
        Objects.requireNonNull(command, "command must not be null");
        validateCandidates(command.scope(), command.rankedCandidates());
        if (command.quality() == RetrievalQuality.FAILED) {
            if (!command.rankedCandidates().isEmpty()) {
                throw new IllegalArgumentException("FAILED retrieval must not contain candidates");
            }
            return emptyPackage(command, EvidenceLimitationCode.RETRIEVAL_FAILED);
        }

        int selectedCount = Math.min(command.budget().maxChunks(), command.rankedCandidates().size());
        if ((command.quality() == RetrievalQuality.STRONG || command.quality() == RetrievalQuality.LIMITED)
                && selectedCount == 0) {
            throw new IllegalArgumentException(command.quality() + " retrieval requires selected chunk evidence");
        }

        List<HybridCandidate> selectedCandidates = command.rankedCandidates().subList(0, selectedCount);
        List<EvidenceChunk> chunks = new ArrayList<>(selectedCount);
        LinkedHashSet<EvidenceLimitationCode> limitationCodes = new LinkedHashSet<>();
        if (selectedCount < command.rankedCandidates().size()) {
            limitationCodes.add(EvidenceLimitationCode.CHUNK_BUDGET_APPLIED);
        }
        for (int index = 0; index < selectedCandidates.size(); index++) {
            HybridCandidate candidate = selectedCandidates.get(index);
            chunks.add(toEvidenceChunk(candidate, index + 1));
            if ("LIMITED".equals(candidate.quality())) {
                limitationCodes.add(EvidenceLimitationCode.LIMITED_CHUNK_SOURCE_QUALITY);
            } else if ("POOR".equals(candidate.quality())) {
                limitationCodes.add(EvidenceLimitationCode.POOR_CHUNK_SOURCE_QUALITY);
            }
        }

        List<EvidenceVisual> eligibleVisuals = collectVisuals(command, selectedCandidates, limitationCodes);
        if (eligibleVisuals.size() > command.budget().maxVisuals()) {
            limitationCodes.add(EvidenceLimitationCode.VISUAL_BUDGET_APPLIED);
        }
        List<EvidenceVisual> selectedVisuals = List.copyOf(eligibleVisuals.subList(
                0, Math.min(command.budget().maxVisuals(), eligibleVisuals.size())));
        for (EvidenceVisual visual : selectedVisuals) {
            if ("LIMITED".equals(visual.interpretationStatus())) {
                limitationCodes.add(EvidenceLimitationCode.LIMITED_VISUAL_INTERPRETATION);
            } else if ("UNASSESSED".equals(visual.interpretationStatus())) {
                limitationCodes.add(EvidenceLimitationCode.UNASSESSED_VISUAL_REFERENCE_ONLY);
            }
        }
        if (command.quality() == RetrievalQuality.INSUFFICIENT && chunks.isEmpty()) {
            limitationCodes.add(EvidenceLimitationCode.INSUFFICIENT_EVIDENCE);
        }

        List<EvidenceSourceReference> references = sourceReferences(chunks, selectedVisuals);
        RetrievalDiagnostics diagnostics = diagnostics(command, chunks, selectedVisuals, selectedCandidates);
        return new EvidencePackage(
                command.quality(), command.scope().groundingMode(), chunks, selectedVisuals,
                references, limitations(limitationCodes), diagnostics);
    }

    private EvidencePackage emptyPackage(Command command, EvidenceLimitationCode limitation) {
        RetrievalDiagnostics diagnostics = new RetrievalDiagnostics(
                command.rankedCandidates().size(), 0, List.of(), List.of(), Set.of(), Set.of(), command.quality());
        return new EvidencePackage(
                command.quality(), command.scope().groundingMode(), List.of(), List.of(), List.of(),
                List.of(new EvidenceLimitation(limitation)), diagnostics);
    }

    private static void validateCandidates(RetrievalScope scope, List<HybridCandidate> candidates) {
        Set<UUID> chunkIds = new LinkedHashSet<>();
        for (HybridCandidate candidate : candidates) {
            if (!chunkIds.add(candidate.chunkId())) {
                throw new IllegalArgumentException("rankedCandidates must not contain duplicate chunkIds");
            }
            if (!scope.allows(candidate.materialVersionId(), candidate.documentNodeId())) {
                throw new IllegalArgumentException("ranked candidate is outside RetrievalScope");
            }
        }
    }

    private static EvidenceChunk toEvidenceChunk(HybridCandidate candidate, int rank) {
        return new EvidenceChunk(
                rank, candidate.chunkId(), candidate.materialId(), candidate.materialVersionId(),
                candidate.documentNodeId(), candidate.chunkIndex(), candidate.content(), candidate.pageStart(),
                candidate.pageEnd(), candidate.headingPath(), candidate.contentType(), candidate.extractionMethod(),
                candidate.quality());
    }

    private List<EvidenceVisual> collectVisuals(
            Command command, List<HybridCandidate> selectedCandidates, Set<EvidenceLimitationCode> limitations) {
        if (command.visualIntent() == VisualIntent.TEXT_ONLY || selectedCandidates.isEmpty()) {
            return List.of();
        }
        List<String> concept = normalizedWords(command.intendedVisualConcept());
        if (!isSpecificConcept(concept)) {
            return List.of();
        }
        Set<String> queryTerms = conceptTerms(command.retrievalQuery());
        RetrievalScope scope = command.scope();
        Map<UUID, SelectedChunk> selectedByChunk = new LinkedHashMap<>();
        selectedCandidates.forEach(candidate -> selectedByChunk.put(
                candidate.chunkId(), new SelectedChunk(selectedByChunk.size() + 1, candidate)));
        var selectedIds = Set.copyOf(selectedByChunk.keySet());
        List<EvidenceVisualSource> sources = Objects.requireNonNull(
                command.visualIntent() == VisualIntent.APPROVED_IDENTIFICATION
                        ? visuals.findApprovedVisuals(scope, selectedIds, command.intendedVisualConcept())
                        : visuals.findLinkedVisuals(scope, selectedIds),
                "visual repository must not return null");
        Map<UUID, VisualAccumulator> byVisual = new LinkedHashMap<>();
        for (EvidenceVisualSource source : sources) {
            Objects.requireNonNull(source, "visual repository rows must not contain null");
            SelectedChunk selected = selectedByChunk.get(source.selectedChunkId());
            if (selected == null
                    || !selected.candidate().materialId().equals(source.materialId())
                    || !selected.candidate().materialVersionId().equals(source.materialVersionId())
                    || !scope.allows(source.materialVersionId(), source.documentNodeId())) {
                throw new IllegalStateException("visual repository returned evidence outside selected authorized scope");
            }
            byVisual.computeIfAbsent(source.visualId(), ignored -> new VisualAccumulator(source))
                    .add(source, selected);
        }
        List<RankedVisual> relevantVisuals = new ArrayList<>();
        for (VisualAccumulator visual : byVisual.values()) {
            boolean allowed = switch (visual.canonical.interpretationStatus()) {
                case "SUPPORTED", "LIMITED" -> true;
                case "UNASSESSED" -> command.visualIntent() == VisualIntent.SOURCE_REFERENCE_ONLY;
                case "UNSUPPORTED", "FAILED" -> false;
                default -> throw new IllegalStateException("visual repository returned unknown interpretation status");
            };
            if (!visual.mentionsConcept(concept)) {
                continue;
            }
            if (allowed) {
                relevantVisuals.add(visual.toRankedVisual(visual.relevance(queryTerms)));
            } else {
                limitations.add(EvidenceLimitationCode.VISUAL_EXCLUDED_BY_INTERPRETATION_STATUS);
            }
        }
        return relevantVisuals.stream()
                .sorted(Comparator.comparingInt(RankedVisual::relevance).reversed()
                        .thenComparingInt(RankedVisual::firstRank)
                        .thenComparing(Comparator.comparingInt(RankedVisual::association).reversed())
                        .thenComparingInt(result -> result.visual().pageNumber())
                        .thenComparing(result -> result.visual().visualId()))
                .map(RankedVisual::visual)
                .toList();
    }

    private static Set<String> conceptTerms(String text) {
        if (text == null) {
            return Set.of();
        }
        Set<String> terms = new LinkedHashSet<>();
        var tokens = CONCEPT_TOKEN.matcher(text.toLowerCase(Locale.ROOT));
        while (tokens.find()) {
            String term = tokens.group();
            if (!GENERIC_TERMS.contains(term)) {
                terms.add(term);
            }
        }
        return terms;
    }

    private static List<String> normalizedWords(String text) {
        if (text == null) {
            return List.of();
        }
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        return ANCHOR_TOKEN.matcher(normalized).results().map(MatchResult::group).toList();
    }

    private static boolean isSpecificConcept(List<String> concept) {
        if (concept.size() == 1 && ANATOMICAL_QUALIFIERS.contains(concept.getFirst())) {
            return false;
        }
        return concept.stream().anyMatch(term -> CONCEPT_TOKEN.matcher(term).matches()
                && !GENERIC_TERMS.contains(term)
                && !BROAD_ANATOMY_TERMS.contains(term)
                && !GENERIC_ANCHOR_TERMS.contains(term));
    }

    private static List<EvidenceSourceReference> sourceReferences(
            List<EvidenceChunk> chunks, List<EvidenceVisual> visuals) {
        List<EvidenceSourceReference> references = new ArrayList<>(chunks.size() + visuals.size());
        for (EvidenceChunk chunk : chunks) {
            Integer page = Objects.equals(chunk.pageStart(), chunk.pageEnd()) ? chunk.pageStart() : null;
            references.add(new EvidenceSourceReference(
                    EvidenceReferenceKind.CHUNK, chunk.materialId(), chunk.materialVersionId(),
                    chunk.documentNodeId(), chunk.chunkId(), null, page));
        }
        for (EvidenceVisual visual : visuals) {
            references.add(new EvidenceSourceReference(
                    EvidenceReferenceKind.VISUAL, visual.materialId(), visual.materialVersionId(),
                    visual.documentNodeId(), null, visual.visualId(), visual.pageNumber()));
        }
        return List.copyOf(references);
    }

    private static RetrievalDiagnostics diagnostics(
            Command command,
            List<EvidenceChunk> chunks,
            List<EvidenceVisual> visuals,
            List<HybridCandidate> selectedCandidates) {
        LinkedHashSet<UUID> sourceMaterials = new LinkedHashSet<>();
        chunks.forEach(chunk -> sourceMaterials.add(chunk.materialId()));
        visuals.forEach(visual -> sourceMaterials.add(visual.materialId()));
        LinkedHashSet<UUID> generations = new LinkedHashSet<>();
        selectedCandidates.forEach(candidate -> candidate.vectorSignal()
                .ifPresent(signal -> generations.add(signal.indexGenerationId())));
        return new RetrievalDiagnostics(
                command.rankedCandidates().size(), chunks.size(),
                chunks.stream().map(EvidenceChunk::chunkId).toList(),
                visuals.stream().map(EvidenceVisual::visualId).toList(),
                sourceMaterials, generations, command.quality());
    }

    private static List<EvidenceLimitation> limitations(Set<EvidenceLimitationCode> codes) {
        return codes.stream().map(EvidenceLimitation::new).toList();
    }

    public record Command(
            RetrievalScope scope,
            List<HybridCandidate> rankedCandidates,
            RetrievalQuality quality,
            EvidencePackageBudget budget,
            String retrievalQuery,
            String intendedVisualConcept,
            VisualIntent visualIntent) {
        public Command {
            Objects.requireNonNull(scope, "scope must not be null");
            rankedCandidates = List.copyOf(Objects.requireNonNull(
                    rankedCandidates, "rankedCandidates must not be null"));
            Objects.requireNonNull(quality, "quality must not be null");
            Objects.requireNonNull(budget, "budget must not be null");
            Objects.requireNonNull(retrievalQuery, "retrievalQuery must not be null");
            Objects.requireNonNull(visualIntent, "visualIntent must not be null");
            if (visualIntent != VisualIntent.TEXT_ONLY && retrievalQuery.isBlank()) {
                throw new IllegalArgumentException("visual retrieval requires a query");
            }
        }
    }

    public enum VisualIntent {
        TEXT_ONLY,
        /** Original source metadata with no claim about image interpretation. */
        SOURCE_REFERENCE_ONLY,
        INTERPRETATION_REQUIRED,
        APPROVED_IDENTIFICATION
    }

    private static final class VisualAccumulator {
        private final EvidenceVisualSource canonical;
        private final Set<UUID> linkedChunkIds = new LinkedHashSet<>();
        private final Set<String> relationshipTypes = new LinkedHashSet<>();
        private int firstRank = Integer.MAX_VALUE;
        private int association;

        private VisualAccumulator(EvidenceVisualSource canonical) {
            this.canonical = canonical;
        }

        private void add(EvidenceVisualSource source, SelectedChunk selected) {
            if (!sameMetadata(canonical, source)) {
                throw new IllegalStateException("conflicting metadata for linked visual " + canonical.visualId());
            }
            linkedChunkIds.add(source.selectedChunkId());
            relationshipTypes.add(source.relationshipType());
            firstRank = Math.min(firstRank, selected.rank());
            boolean sameNode = source.documentNodeId() != null
                    && source.documentNodeId().equals(selected.candidate().documentNodeId());
            boolean directLink = "CAPTION_FOR".equals(source.relationshipType())
                    || "REFERENCES".equals(source.relationshipType());
            association = Math.max(association, (sameNode ? 1 : 0) + (directLink ? 2 : 0));
        }

        private boolean mentionsConcept(List<String> concept) {
            return Collections.indexOfSubList(normalizedWords(canonical.caption()), concept) >= 0
                    || Collections.indexOfSubList(normalizedWords(canonical.nearbyText()), concept) >= 0;
        }

        private int relevance(Set<String> queryTerms) {
            Set<String> caption = conceptTerms(canonical.caption());
            Set<String> nearby = conceptTerms(canonical.nearbyText());
            int score = 0;
            int matches = 0;
            for (String term : queryTerms) {
                boolean inCaption = caption.contains(term);
                if (inCaption || nearby.contains(term)) {
                    matches++;
                    if (!BROAD_ANATOMY_TERMS.contains(term)) {
                        score += inCaption ? 2 : 1;
                    }
                }
            }
            return matches >= Math.min(2, queryTerms.size()) ? score : 0;
        }

        private RankedVisual toRankedVisual(int relevance) {
            return new RankedVisual(relevance, firstRank, association, new EvidenceVisual(
                    canonical.visualId(), canonical.materialId(), canonical.materialVersionId(),
                    canonical.documentNodeId(), canonical.pageNumber(), canonical.visualType(), canonical.caption(),
                    canonical.nearbyText(), canonical.interpretationStatus(), linkedChunkIds, relationshipTypes));
        }

        private static boolean sameMetadata(EvidenceVisualSource left, EvidenceVisualSource right) {
            return left.visualId().equals(right.visualId())
                    && left.materialId().equals(right.materialId())
                    && left.materialVersionId().equals(right.materialVersionId())
                    && Objects.equals(left.documentNodeId(), right.documentNodeId())
                    && left.pageNumber() == right.pageNumber()
                    && left.visualType().equals(right.visualType())
                    && Objects.equals(left.caption(), right.caption())
                    && Objects.equals(left.nearbyText(), right.nearbyText())
                    && left.interpretationStatus().equals(right.interpretationStatus());
        }
    }

    private record RankedVisual(int relevance, int firstRank, int association, EvidenceVisual visual) {}

    private record SelectedChunk(int rank, HybridCandidate candidate) {}
}
