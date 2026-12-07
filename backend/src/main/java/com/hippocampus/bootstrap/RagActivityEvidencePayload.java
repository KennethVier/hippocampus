package com.hippocampus.bootstrap;

import java.util.List;
import java.util.Objects;

import com.hippocampus.learning.port.ActivityEvidencePort;
import com.hippocampus.materials.domain.SourceReference;
import com.hippocampus.rag.domain.EvidencePackage;
import com.hippocampus.rag.domain.RetrievalScope;

public record RagActivityEvidencePayload(EvidencePackage evidencePackage, RetrievalScope scope,
        List<SourceReference> references) implements ActivityEvidencePort.EvidencePayload {
    public RagActivityEvidencePayload {
        Objects.requireNonNull(evidencePackage);
        references = List.copyOf(references);
    }

    public RagActivityEvidencePayload(EvidencePackage evidencePackage) {
        this(evidencePackage, null, List.of());
    }
}
