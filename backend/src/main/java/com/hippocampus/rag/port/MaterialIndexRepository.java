package com.hippocampus.rag.port;

import com.hippocampus.materials.domain.ClaimedProcessingJob;

public interface MaterialIndexRepository {
    /** Verify and persist this transition in the job completion transaction. False indicates loss of ownership. */
    boolean verifyAndPublish(ClaimedProcessingJob job, String chunkingVersion);
}
