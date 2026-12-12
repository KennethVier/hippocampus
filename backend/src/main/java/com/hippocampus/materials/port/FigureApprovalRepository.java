package com.hippocampus.materials.port;

import java.util.Optional;
import java.util.UUID;

public interface FigureApprovalRepository {
    record Review(UUID ownerId, UUID materialId, UUID versionId, UUID visualId, UUID chunkId,
                 String contentHash, String contextHash, String target, String observation) {
        public Review {
            if (ownerId == null || materialId == null || versionId == null || visualId == null || chunkId == null
                    || contentHash == null || !contentHash.matches("[0-9a-f]{64}")
                    || contextHash == null || !contextHash.matches("[0-9a-f]{64}")
                    || target == null || target.isBlank() || !target.equals(target.strip()) || target.length() > 160
                    || observation == null || observation.isBlank() || observation.length() > 600) {
                throw new IllegalArgumentException("Incomplete figure review");
            }
        }
    }

    Optional<BinaryObjectKey> authorizedOriginal(Review review);
    UUID recordVerified(Review review);
    void revoke(UUID ownerId, UUID approvalId);
}
