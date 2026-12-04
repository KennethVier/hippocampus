package com.hippocampus.rag.application;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.MemoryCacheImageInputStream;

import com.hippocampus.materials.domain.VisualInterpretationStatus;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.materials.port.BinaryObjectStoreException;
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
    private static final int MAX_DIMENSION = 4096;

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
        List<LinkedImage> matches = images.findLinkedImage(scope, source, selectedLinks);
        if (matches.isEmpty()) {
            throw unavailable();
        }
        LinkedImage stored = matches.getFirst();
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
        BoundedImageOutput output = new BoundedImageOutput();
        try {
            storage.get(stored.storageKey(), output);
        } catch (BinaryObjectStoreException failure) {
            throw unavailable();
        }
        byte[] bytes = output.toByteArray();
        if (!stored.contentHash().equals(sha256(bytes))) {
            throw unavailable();
        }
        return new Image(scope, source, matches.stream().map(LinkedImage::chunkId)
                .collect(Collectors.toUnmodifiableSet()), interpretationStatus, requireFormat(bytes), bytes);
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

    private static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException failure) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", failure);
        }
    }

    private static Format requireFormat(byte[] bytes) {
        try (MemoryCacheImageInputStream input =
                     new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw unavailable();
            }
            ImageReader reader = readers.next();
            try {
                Format format = switch (reader.getFormatName().toLowerCase(Locale.ROOT)) {
                    case "png" -> Format.PNG;
                    case "jpeg" -> Format.JPEG;
                    default -> throw unavailable();
                };
                reader.setInput(input, true, true);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                    throw unavailable();
                }
                return format;
            } finally {
                reader.dispose();
            }
        } catch (IOException failure) {
            throw unavailable();
        }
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
        private final Format format;
        private final byte[] bytes;

        private Image(RetrievalScope scope, EvidenceSourceReference source, Set<UUID> linkedChunkIds,
                VisualInterpretationStatus interpretationStatus, Format format, byte[] bytes) {
            this.scope = scope;
            this.source = source;
            this.linkedChunkIds = linkedChunkIds;
            this.interpretationStatus = interpretationStatus;
            this.format = format;
            this.bytes = bytes;
        }

        public RetrievalScope scope() { return scope; }
        public EvidenceSourceReference source() { return source; }
        public Set<UUID> linkedChunkIds() { return linkedChunkIds; }
        public VisualInterpretationStatus interpretationStatus() { return interpretationStatus; }
        public Format format() { return format; }
        public byte[] bytes() { return bytes.clone(); }
    }

    private static final class BoundedImageOutput extends ByteArrayOutputStream {
        @Override
        public synchronized void write(int value) {
            requireCapacity(1);
            super.write(value);
        }

        @Override
        public synchronized void write(byte[] bytes, int offset, int length) {
            requireCapacity(length);
            super.write(bytes, offset, length);
        }

        private void requireCapacity(int additional) {
            if (additional > MAX_BYTES - count) {
                throw unavailable();
            }
        }
    }
}
