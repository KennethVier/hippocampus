package com.hippocampus.rag.application;

import com.hippocampus.materials.application.ProcessingJobOwnershipLostException;
import com.hippocampus.materials.application.ProcessingStageHandler;
import com.hippocampus.materials.domain.ClaimedProcessingJob;
import com.hippocampus.materials.domain.ProcessingJobType;
import com.hippocampus.rag.port.MaterialIndexRepository;

public record IndexMaterialStageHandler(ProcessingJobType jobType, MaterialIndexRepository indexes)
        implements ProcessingStageHandler {
    @Override
    public void handle(ClaimedProcessingJob job) {
        if (jobType != job.jobType() || !indexes.verifyAndPublish(job, EmbedMaterialVersion.CHUNKING_VERSION)) {
            throw new ProcessingJobOwnershipLostException();
        }
    }
}
