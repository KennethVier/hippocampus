package com.hippocampus.rag.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import com.hippocampus.materials.port.ReadVerifiedFigure;
import com.hippocampus.materials.domain.VisualInterpretationStatus;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.rag.domain.EvidencePackage;
import com.hippocampus.rag.domain.EvidenceReferenceKind;
import com.hippocampus.rag.domain.EvidenceSourceReference;
import com.hippocampus.rag.domain.EvidenceVisual;
import com.hippocampus.rag.domain.RetrievalScope;
import com.hippocampus.rag.domain.RetrievalScopeTarget;
import com.hippocampus.rag.port.EvidenceImageRepository;
import com.hippocampus.rag.port.EvidenceImageRepository.LinkedImage;

/** Resolves one visual from owned, scoped evidence and reads its private binary. */
public final class LoadEvidenceImage {
    static final int MAX_BYTES = 5_000_000;

    private final BuildRetrievalScope retrievalScopes;
    private final EvidenceImageRepository images;
    private final BinaryObjectStore storage;

    public LoadEvidenceImage(
            BuildRetrievalScope retrievalScopes, EvidenceImageRepository images, BinaryObjectStore storage) {
        this.retrievalScopes = Objects.requireNonNull(retrievalScopes);
        this.images = Objects.requireNonNull(images);
        this.storage = Objects.requireNonNull(storage);
    }

    public Image execute(RetrievalScope retrievedScope, EvidencePackage evidence, UUID visualId) {
        return load(retrievedScope, evidence, visualId, null);
    }

    public Image forIdentification(RetrievalScope scope, EvidencePackage evidence, UUID visualId, String target) {
        return load(scope, evidence, visualId, Objects.requireNonNull(target));
    }

    private Image load(RetrievalScope retrievedScope, EvidencePackage evidence, UUID visualId, String target) {
        Objects.requireNonNull(retrievedScope);
        Objects.requireNonNull(evidence);
        Objects.requireNonNull(visualId);
        RetrievalScope currentScope = retrievalScopes.execute(
                new BuildRetrievalScope.Query(retrievedScope.topicId(), retrievedScope.groundingMode()));
        if (!retrievedScope.userId().equals(currentScope.userId())
                || retrievedScope.groundingMode() != evidence.groundingMode()) {
            throw unavailable();
        }
        RetrievalScope scope = intersect(retrievedScope, currentScope);
        EvidenceVisual visual = evidence.visuals().stream()
                .filter(candidate -> candidate.visualId().equals(visualId))
                .findFirst().orElseThrow(LoadEvidenceImage::unavailable);
        if (!scope.allows(visual.materialVersionId(), visual.documentNodeId())) {
            throw unavailable();
        }
        VisualInterpretationStatus retrievedStatus = switch (visual.interpretationStatus()) {
            case "SUPPORTED" -> VisualInterpretationStatus.SUPPORTED;
            case "LIMITED" -> VisualInterpretationStatus.LIMITED;
            default -> throw unavailable();
        };
        EvidenceSourceReference source = evidence.sourceReferences().stream()
                .filter(reference -> reference.kind() == EvidenceReferenceKind.VISUAL
                        && visualId.equals(reference.visualId()))
                .findFirst().orElseThrow(LoadEvidenceImage::unavailable);
        Set<UUID> selectedLinks = evidence.chunks().stream()
                .filter(chunk -> visual.linkedChunkIds().contains(chunk.chunkId())
                        && chunk.materialId().equals(visual.materialId())
                        && chunk.materialVersionId().equals(visual.materialVersionId())
                        && scope.allows(chunk.materialVersionId(), chunk.documentNodeId()))
                .map(chunk -> chunk.chunkId())
                .collect(Collectors.toUnmodifiableSet());
        if (selectedLinks.isEmpty()) {
            throw unavailable();
        }
        List<LinkedImage> matches = target == null ? images.findLinkedImage(scope, source, selectedLinks)
                : images.findApprovedImage(scope, source, selectedLinks, target);
        if (matches.isEmpty()) {
            throw unavailable();
        }
        LinkedImage stored = matches.getFirst();
        if (target != null && (matches.size() != 1 || stored.approvalId() == null
                || !selectedLinks.equals(Set.of(stored.chunkId()))
                || evidence.chunks().stream().noneMatch(chunk -> chunk.chunkId().equals(stored.chunkId())
                        && chunk.content().equals(stored.reviewedContent())))) {
            throw unavailable();
        }
        if (matches.stream().anyMatch(match -> !selectedLinks.contains(match.chunkId())
                || !stored.storageKey().equals(match.storageKey())
                || !stored.contentHash().equals(match.contentHash())
                || (match.interpretationStatus() != VisualInterpretationStatus.SUPPORTED
                        && match.interpretationStatus() != VisualInterpretationStatus.LIMITED))) {
            throw unavailable();
        }
        VisualInterpretationStatus interpretationStatus =
                matches.stream().anyMatch(match -> match.interpretationStatus() == VisualInterpretationStatus.LIMITED)
                        ? VisualInterpretationStatus.LIMITED : retrievedStatus;
        var binary = ReadVerifiedFigure.read(storage, stored.storageKey(), stored.contentHash());
        return new Image(scope, source, matches.stream().map(LinkedImage::chunkId)
                .collect(Collectors.toUnmodifiableSet()), interpretationStatus, stored.approvalId(), target, "image/png".equals(binary.mediaType()) ? Format.PNG : Format.JPEG, binary.bytes());
    }

    private static RetrievalScope intersect(RetrievalScope retrieved, RetrievalScope current) {
        List<RetrievalScopeTarget> targets = new ArrayList<>();
        for (RetrievalScopeTarget target : retrieved.targets()) {
            UUID version = target.materialVersionId();
            if (target.allowsWholeMaterialVersion()) {
                current.targets().stream()
                        .filter(allowed -> allowed.materialVersionId().equals(version))
                        .findFirst().ifPresent(targets::add);
            } else {
                Set<UUID> allowedNodes = target.documentNodeIds().stream()
                        .filter(node -> current.allows(version, node))
                        .collect(Collectors.toUnmodifiableSet());
                if (!allowedNodes.isEmpty()) {
                    targets.add(new RetrievalScopeTarget(version, allowedNodes));
                }
            }
        }
        return new RetrievalScope(retrieved.userId(), retrieved.topicId(), retrieved.groundingMode(), targets);
    }

    private static IllegalArgumentException unavailable() {
        return new IllegalArgumentException("Source image is unavailable or outside authorized limits");
    }

    public enum Format {
        PNG("image/png"),
        JPEG("image/jpeg");

        private final String mediaType;

        Format(String mediaType) {
            this.mediaType = mediaType;
        }

        public String mediaType() {
            return mediaType;
        }
    }

    /** Created only after scope, stored provenance and payload checks succeed. */
    public static final class Image {
        private final RetrievalScope scope;
        private final EvidenceSourceReference source;
        private final Set<UUID> linkedChunkIds;
        private final VisualInterpretationStatus interpretationStatus;
        private final UUID approvalId;
        private final String approvedTarget;
        private final Format format;
        private final byte[] bytes;

        private Image(RetrievalScope scope, EvidenceSourceReference source, Set<UUID> linkedChunkIds,
                VisualInterpretationStatus interpretationStatus, UUID approvalId, String approvedTarget, Format format, byte[] bytes) {
            this.scope = scope;
            this.source = source;
            this.linkedChunkIds = linkedChunkIds;
            this.interpretationStatus = interpretationStatus;
            this.approvalId = approvalId;
            this.approvedTarget = approvedTarget;
            this.format = format;
            this.bytes = bytes;
        }

        public RetrievalScope scope() { return scope; }
        public EvidenceSourceReference source() { return source; }
        public Set<UUID> linkedChunkIds() { return linkedChunkIds; }
        public VisualInterpretationStatus interpretationStatus() { return interpretationStatus; }
        public UUID approvalId() { return approvalId; }
        public String approvedTarget() { return approvedTarget; }
        public Format format() { return format; }
        public byte[] bytes() { return bytes.clone(); }
    }
}
