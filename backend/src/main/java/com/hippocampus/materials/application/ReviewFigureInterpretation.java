package com.hippocampus.materials.application;

import java.util.UUID;
import java.util.function.Supplier;

import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.materials.port.FigureApprovalRepository;
import com.hippocampus.materials.port.FigureApprovalRepository.Review;
import com.hippocampus.materials.port.ReadVerifiedFigure;

/** Offline operator use case. Authority comes from the authenticated persistence session. */
public final class ReviewFigureInterpretation {
    private final FigureApprovalRepository repository;
    private final Supplier<BinaryObjectStore> storage;

    public ReviewFigureInterpretation(FigureApprovalRepository repository, Supplier<BinaryObjectStore> storage) {
        this.repository = repository;
        this.storage = storage;
    }

    public UUID approve(Review review) {
        var key = repository.authorizedOriginal(review)
                .orElseThrow(() -> new IllegalArgumentException("Figure review unavailable"));
        ReadVerifiedFigure.read(storage.get(), key, review.contentHash());
        return repository.recordVerified(review);
    }

    public void revoke(UUID ownerId, UUID approvalId) {
        repository.revoke(ownerId, approvalId);
    }
}
