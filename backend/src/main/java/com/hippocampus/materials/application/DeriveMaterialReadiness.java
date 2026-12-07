package com.hippocampus.materials.application;

import java.util.UUID;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import com.hippocampus.materials.domain.MaterialReadiness;
import com.hippocampus.materials.port.MaterialReadinessRepository;

public class DeriveMaterialReadiness {
    private final MaterialReadinessRepository materials;
    public DeriveMaterialReadiness(MaterialReadinessRepository materials) { this.materials = materials; }

    /** Returns whether this version is the usable active version after the transition. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean execute(UUID transitionedJobId) {
        return materials.lockAndRead(transitionedJobId).map(snapshot -> {
            var state = MaterialReadiness.derive(snapshot.facts());
            boolean affectsParent = snapshot.latestVersion()
                    || snapshot.versionId().equals(snapshot.activeVersionId());
            String parent = affectsParent
                    ? MaterialReadiness.parent(state, snapshot.parentStatus(), snapshot.activeVersionId(),
                            snapshot.versionId(), snapshot.activeVersionStatus())
                    : snapshot.parentStatus();
            materials.update(snapshot, state, parent);
            return snapshot.versionId().equals(snapshot.activeVersionId()) &&
                    (state == MaterialReadiness.State.READY || state == MaterialReadiness.State.PARTIALLY_READY);
        }).orElse(false);
    }
}
