package com.hippocampus.rag.port;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hippocampus.materials.domain.VisualInterpretationStatus;
import com.hippocampus.materials.port.BinaryObjectKey;
import com.hippocampus.rag.domain.EvidenceSourceReference;
import com.hippocampus.rag.domain.RetrievalScope;

public interface EvidenceImageRepository {
    List<LinkedImage> findLinkedImage(
            RetrievalScope scope, EvidenceSourceReference visual, Set<UUID> selectedChunkIds);

    default List<LinkedImage> findApprovedImage(
            RetrievalScope scope, EvidenceSourceReference visual, Set<UUID> selectedChunkIds, String target) {
        return List.of();
    }

    record LinkedImage(UUID chunkId, BinaryObjectKey storageKey, String contentHash,
            VisualInterpretationStatus interpretationStatus, UUID approvalId, String reviewedContent) {
        public LinkedImage(UUID chunkId, BinaryObjectKey storageKey, String contentHash, VisualInterpretationStatus status) {
            this(chunkId, storageKey, contentHash, status, null, null);
        }
    }
}
