package com.hippocampus.testing;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import javax.imageio.ImageIO;

import com.hippocampus.identity.domain.AuthenticatedUser;
import com.hippocampus.materials.domain.VisualInterpretationStatus;
import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.rag.application.BuildRetrievalScope;
import com.hippocampus.rag.application.LoadEvidenceImage;
import com.hippocampus.rag.domain.EvidenceChunk;
import com.hippocampus.rag.domain.EvidenceLimitation;
import com.hippocampus.rag.domain.EvidenceLimitationCode;
import com.hippocampus.rag.domain.EvidencePackage;
import com.hippocampus.rag.domain.EvidenceReferenceKind;
import com.hippocampus.rag.domain.EvidenceSourceReference;
import com.hippocampus.rag.domain.EvidenceVisual;
import com.hippocampus.rag.domain.GroundingMode;
import com.hippocampus.rag.domain.RetrievalDiagnostics;
import com.hippocampus.rag.domain.RetrievalQuality;
import com.hippocampus.rag.domain.RetrievalScope;
import com.hippocampus.rag.domain.RetrievalScopeTarget;
import com.hippocampus.rag.port.EvidenceImageRepository;
import com.hippocampus.rag.port.RetrievalScopeSource;

public final class EvidenceImageFixture {
    public static final UUID TOPIC = new UUID(0, 1);
    public static final UUID MATERIAL = new UUID(0, 2);
    public static final UUID VERSION = new UUID(0, 3);
    public static final UUID NODE = new UUID(0, 4);
    public static final UUID CHUNK = new UUID(0, 5);
    public static final UUID VISUAL = new UUID(0, 6);
    public static final BinaryObjectKey STORAGE_KEY = new BinaryObjectKey("private/original-figure");
    public static final EvidenceSourceReference VISUAL_SOURCE =
            new EvidenceSourceReference(EvidenceReferenceKind.VISUAL, MATERIAL, VERSION, NODE, null, VISUAL, 1);

    private EvidenceImageFixture() {}

    public static EvidencePackage evidence() {
        return evidence(VisualInterpretationStatus.SUPPORTED);
    }

    public static EvidencePackage evidence(VisualInterpretationStatus status) {
        EvidenceChunk chunk = new EvidenceChunk(1, CHUNK, MATERIAL, VERSION, NODE, 1,
                "The AV node delays cardiac conduction.", 1, 1, List.of(), "TEXT", "NATIVE", "HIGH");
        EvidenceVisual visual = new EvidenceVisual(VISUAL, MATERIAL, VERSION, NODE, 1,
                "ANATOMY_DIAGRAM", "Cardiac conduction", null, status.name(), Set.of(CHUNK), Set.of("NEARBY"));
        EvidenceSourceReference chunkSource = new EvidenceSourceReference(
                EvidenceReferenceKind.CHUNK, MATERIAL, VERSION, NODE, CHUNK, null, 1);
        List<EvidenceLimitation> limitations = status == VisualInterpretationStatus.LIMITED
                ? List.of(new EvidenceLimitation(EvidenceLimitationCode.LIMITED_VISUAL_INTERPRETATION)) : List.of();
        return new EvidencePackage(RetrievalQuality.STRONG, GroundingMode.STRICT_SOURCE,
                List.of(chunk), List.of(visual), List.of(chunkSource, VISUAL_SOURCE), limitations,
                new RetrievalDiagnostics(1, 1, List.of(CHUNK), List.of(VISUAL), Set.of(MATERIAL), Set.of(),
                        RetrievalQuality.STRONG));
    }

    public static RetrievalScope scope(UUID user, Set<UUID> nodes) {
        return new RetrievalScope(user, TOPIC, GroundingMode.STRICT_SOURCE,
                List.of(new RetrievalScopeTarget(VERSION, nodes)));
    }

    public static LoadEvidenceImage.Image load(UUID user) {
        return load(user, evidence(), VisualInterpretationStatus.SUPPORTED);
    }

    public static LoadEvidenceImage.Image load(UUID user, EvidencePackage evidence,
            VisualInterpretationStatus persistedStatus) {
        byte[] bytes = imageBytes("png", 1);
        return loader(user, List.of(new RetrievalScopeSource(VERSION, NODE)),
                (scope, source, chunks) -> List.of(storedImage(bytes, persistedStatus)), storage(bytes))
                .execute(scope(user, Set.of(NODE)), evidence, VISUAL);
    }

    public static LoadEvidenceImage loader(UUID user, List<RetrievalScopeSource> currentSources,
            EvidenceImageRepository images, BinaryObjectStore storage) {
        return new LoadEvidenceImage(new BuildRetrievalScope(
                () -> new AuthenticatedUser(user), (userId, topicId) -> currentSources), images, storage);
    }

    public static EvidenceImageRepository.LinkedImage storedImage(byte[] bytes) {
        return storedImage(bytes, VisualInterpretationStatus.SUPPORTED);
    }

    public static EvidenceImageRepository.LinkedImage storedImage(byte[] bytes, VisualInterpretationStatus status) {
        try {
            return new EvidenceImageRepository.LinkedImage(CHUNK, STORAGE_KEY,
                    HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)), status);
        } catch (NoSuchAlgorithmException failure) {
            throw new AssertionError(failure);
        }
    }

    public static BinaryObjectStore storage(byte[] bytes) {
        BinaryObjectStore storage = mock(BinaryObjectStore.class);
        doAnswer(invocation -> {
            OutputStream destination = invocation.getArgument(1);
            destination.write(bytes);
            return null;
        }).when(storage).get(eq(STORAGE_KEY), any(OutputStream.class));
        return storage;
    }

    public static byte[] imageBytes(String format, int width) {
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(new BufferedImage(width, 1, BufferedImage.TYPE_INT_RGB), format, encoded)) {
                throw new AssertionError("Missing fixture image writer");
            }
            return encoded.toByteArray();
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }
}
