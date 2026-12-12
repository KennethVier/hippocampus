package com.hippocampus.rag.application;

import static com.hippocampus.testing.EvidenceImageFixture.CHUNK;
import static com.hippocampus.testing.EvidenceImageFixture.NODE;
import static com.hippocampus.testing.EvidenceImageFixture.VERSION;
import static com.hippocampus.testing.EvidenceImageFixture.VISUAL;
import static com.hippocampus.testing.EvidenceImageFixture.VISUAL_SOURCE;
import static com.hippocampus.testing.EvidenceImageFixture.evidence;
import static com.hippocampus.testing.EvidenceImageFixture.imageBytes;
import static com.hippocampus.testing.EvidenceImageFixture.loader;
import static com.hippocampus.testing.EvidenceImageFixture.scope;
import static com.hippocampus.testing.EvidenceImageFixture.storage;
import static com.hippocampus.testing.EvidenceImageFixture.storedImage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verifyNoInteractions;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import com.hippocampus.materials.domain.VisualInterpretationStatus;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.rag.port.EvidenceImageRepository;
import com.hippocampus.rag.port.RetrievalScopeSource;

class LoadEvidenceImageTests {
    private static final UUID OWNER = new UUID(0, 10);
    private static final List<RetrievalScopeSource> CURRENT = List.of(new RetrievalScopeSource(VERSION, NODE));

    @ParameterizedTest
    @CsvSource({"png,PNG", "jpeg,JPEG"})
    void returnsImmutableOriginalBytesWithSourceAndCurrentScope(String encoding, LoadEvidenceImage.Format format) {
        byte[] bytes = imageBytes(encoding, 1);
        LoadEvidenceImage imageLoader = loader(OWNER, CURRENT, (scope, source, chunks) -> {
            assertThat(scope).isEqualTo(scope(OWNER, Set.of(NODE)));
            assertThat(source).isEqualTo(VISUAL_SOURCE);
            assertThat(chunks).containsExactly(CHUNK);
            return List.of(storedImage(bytes));
        }, storage(bytes));

        LoadEvidenceImage.Image image = imageLoader.execute(scope(OWNER, Set.of()), evidence(), VISUAL);
        image.bytes()[0]++;

        assertThat(image.bytes()).containsExactly(bytes);
        assertThat(image.scope()).isEqualTo(scope(OWNER, Set.of(NODE)));
        assertThat(image.source()).isEqualTo(VISUAL_SOURCE);
        assertThat(image.linkedChunkIds()).containsExactly(CHUNK);
        assertThat(image.format()).isEqualTo(format);
        assertThat(image.interpretationStatus()).isEqualTo(VisualInterpretationStatus.SUPPORTED);
    }

    @ParameterizedTest
    @CsvSource({"LIMITED,SUPPORTED", "SUPPORTED,LIMITED", "LIMITED,LIMITED"})
    void retainsLimitedFromRetrievedOrCurrentlyPersistedEvidence(
            VisualInterpretationStatus retrieved, VisualInterpretationStatus persisted) {
        byte[] png = imageBytes("png", 1);
        LoadEvidenceImage imageLoader = loader(OWNER, CURRENT,
                (scope, source, chunks) -> List.of(storedImage(png, persisted)), storage(png));

        LoadEvidenceImage.Image image = imageLoader.execute(scope(OWNER, Set.of()), evidence(retrieved), VISUAL);

        assertThat(image.interpretationStatus()).isEqualTo(VisualInterpretationStatus.LIMITED);
    }

    @ParameterizedTest
    @EnumSource(names = {"UNASSESSED", "UNSUPPORTED", "FAILED"})
    void deniesIneligibleRetrievedOrPersistedStatusesBeforeReadingStorage(VisualInterpretationStatus ineligible) {
        BinaryObjectStore storage = mock(BinaryObjectStore.class);
        EvidenceImageRepository images = mock(EvidenceImageRepository.class);
        assertThatThrownBy(() -> loader(OWNER, CURRENT, images, storage)
                .execute(scope(OWNER, Set.of()), evidence(ineligible), VISUAL))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(images);

        byte[] png = imageBytes("png", 1);
        LoadEvidenceImage imageLoader = loader(OWNER, CURRENT,
                (scope, source, chunks) -> List.of(storedImage(png, ineligible)), storage);
        assertThatThrownBy(() -> imageLoader.execute(scope(OWNER, Set.of()), evidence(), VISUAL))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void deniesForeignOutOfScopeAndUnselectedImagesBeforeRepositoryOrStorage() {
        EvidenceImageRepository images = mock(EvidenceImageRepository.class);
        BinaryObjectStore storage = mock(BinaryObjectStore.class);
        LoadEvidenceImage imageLoader = loader(OWNER, CURRENT, images, storage);

        assertThatThrownBy(() -> imageLoader.execute(scope(UUID.randomUUID(), Set.of()), evidence(), VISUAL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> imageLoader.execute(scope(OWNER, Set.of(UUID.randomUUID())), evidence(), VISUAL))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> imageLoader.execute(scope(OWNER, Set.of()), evidence(), UUID.randomUUID()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> loader(OWNER, List.of(), images, storage)
                .execute(scope(OWNER, Set.of(NODE)), evidence(), VISUAL)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(images, storage);
    }

    @Test
    void identificationLoadsOnlyTheExactDecisionAndCurrentReviewedChunk() {
        var scoped = scope(OWNER, Set.of(NODE));
        var evidence = evidence();
        var images = mock(EvidenceImageRepository.class);
        var bytes = imageBytes("png", 1);
        var stored = storedImage(bytes);
        var decision = UUID.randomUUID();
        var reviewed = new EvidenceImageRepository.LinkedImage(CHUNK, stored.storageKey(), stored.contentHash(),
                stored.interpretationStatus(), decision, evidence.chunks().getFirst().content());
        var stale = new EvidenceImageRepository.LinkedImage(CHUNK, stored.storageKey(), stored.contentHash(),
                stored.interpretationStatus(), decision, "A different passage.");
        var target = "Cardiac conduction";
        when(images.findApprovedImage(scoped, VISUAL_SOURCE, Set.of(CHUNK), target))
                .thenReturn(List.of(reviewed)).thenReturn(List.of(stale)).thenReturn(List.of());
        var loader = loader(OWNER, CURRENT, images, storage(bytes));
        var image = loader.forIdentification(scoped, evidence, VISUAL, target);
        assertThat(image.approvalId()).isEqualTo(decision);
        assertThat(image.approvedTarget()).isEqualTo(target);
        assertThatThrownBy(() -> loader.forIdentification(scoped, evidence, VISUAL, target)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> loader.forIdentification(scoped, evidence, VISUAL, target)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> loader.forIdentification(scoped, evidence, VISUAL, "Mitral valve")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void neverReadsStorageWithoutAnAuthoritativeVisualLink() {
        BinaryObjectStore storage = mock(BinaryObjectStore.class);
        LoadEvidenceImage imageLoader = loader(OWNER, CURRENT, (scope, source, chunks) -> List.of(), storage);

        assertThatThrownBy(() -> imageLoader.execute(scope(OWNER, Set.of()), evidence(), VISUAL))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(storage);
    }

    @Test
    void rejectsTamperedEmptyUnsupportedAndOversizedImages() {
        byte[] png = imageBytes("png", 1);
        byte[] tampered = png.clone();
        tampered[tampered.length - 1]++;
        assertRejected(png, tampered);
        for (byte[] unsupported : List.of(new byte[0], imageBytes("gif", 1),
                imageBytes("png", 4097), new byte[LoadEvidenceImage.MAX_BYTES + 1])) {
            assertRejected(unsupported, unsupported);
        }
    }

    private static void assertRejected(byte[] expected, byte[] stored) {
        LoadEvidenceImage imageLoader = loader(OWNER, CURRENT,
                (scope, source, chunks) -> List.of(storedImage(expected)), storage(stored));
        assertThatThrownBy(() -> imageLoader.execute(scope(OWNER, Set.of()), evidence(), VISUAL))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
