package com.hippocampus.materials.application;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import com.hippocampus.materials.port.*;
import com.hippocampus.materials.port.FigureApprovalRepository.Review;
import com.hippocampus.testing.EvidenceImageFixture;

class ReviewFigureInterpretationTests {
    private final FigureApprovalRepository ledger = mock(FigureApprovalRepository.class);
    private final byte[] original = EvidenceImageFixture.imageBytes("png", 2);
    private final Review review = new Review(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), UUID.randomUUID(), EvidenceImageFixture.storedImage(original).contentHash(),
            "1".repeat(64), "Tricuspid valve", "Three leaflet boundaries are visible.");

    @Test
    void verifiesTheAuthorizedOriginalBeforeRecordingTheExactReview() {
        UUID approval = UUID.randomUUID();
        when(ledger.authorizedOriginal(review)).thenReturn(Optional.of(EvidenceImageFixture.STORAGE_KEY));
        when(ledger.recordVerified(review)).thenReturn(approval);
        var service = new ReviewFigureInterpretation(ledger, () -> EvidenceImageFixture.storage(original));
        assertThat(service.approve(review)).isEqualTo(approval);
        verify(ledger).recordVerified(review);
    }

    @Test
    void deniesMissingAuthorityBeforeStorageAndRejectsReplacedBytesBeforeWriting() {
        var storage = mock(BinaryObjectStore.class);
        when(ledger.authorizedOriginal(review)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> new ReviewFigureInterpretation(ledger, () -> storage).approve(review))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(storage);
        when(ledger.authorizedOriginal(review)).thenReturn(Optional.of(EvidenceImageFixture.STORAGE_KEY));
        var replaced = new ReviewFigureInterpretation(ledger, () -> EvidenceImageFixture.storage(EvidenceImageFixture.imageBytes("png", 3)));
        assertThatThrownBy(() -> replaced.approve(review)).isInstanceOf(IllegalArgumentException.class);
        verify(ledger, never()).recordVerified(any());
    }
}
