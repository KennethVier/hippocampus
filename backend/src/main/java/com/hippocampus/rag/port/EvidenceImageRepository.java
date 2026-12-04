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

    record LinkedImage(UUID chunkId, BinaryObjectKey storageKey, String contentHash,
            VisualInterpretationStatus interpretationStatus) {}
}
