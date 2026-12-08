package com.hippocampus.materials.application;

import org.springframework.transaction.annotation.Transactional;

import com.hippocampus.materials.domain.ClaimedProcessingJob;
import com.hippocampus.materials.domain.ProcessingJobType;
import com.hippocampus.materials.port.ProcessingJobStageCompletionRepository;

public class CompleteProcessingStage {
    private final ProcessingJobStageCompletionRepository jobs;

    private final DeriveMaterialReadiness readiness;

    public CompleteProcessingStage(ProcessingJobStageCompletionRepository jobs, DeriveMaterialReadiness readiness) {
        this.readiness = readiness;
        this.jobs = jobs;
    }

    /** These database-only stages publish their facts in the fenced job completion transaction. */
    @Transactional
    public ProcessingStageResult completeIndexTransition(ClaimedProcessingJob job, ProcessingDispatcher dispatcher) {
        if (job.jobType() != ProcessingJobType.INDEX && job.jobType() != ProcessingJobType.ACTIVATE) {
            throw new IllegalArgumentException("Only database index transitions run inside completion");
        }
        ProcessingStageResult result = dispatcher.dispatch(job);
        execute(job, result);
        return result;
    }

    @Transactional
    public void execute(ClaimedProcessingJob job, ProcessingStageResult result) {
        if (job.jobType() != result.executedStage()) {
            throw new IllegalArgumentException("Executed stage does not match the claimed job");
        }
        ProcessingJobType expectedNextStage = ProcessingStageSequence.nextStage(result.executedStage());
        if (result.nextStage() != null && result.nextStage() != expectedNextStage) {
            throw new IllegalArgumentException("Next stage does not follow the processing sequence");
        }
        if (!jobs.completeSuccessfulStage(job, result.nextStage())) {
            throw new ProcessingStageCompletionException(job.jobId(), result.executedStage());
        }
        boolean usableActiveVersion = readiness.execute(job.jobId());
        if (job.jobType() == ProcessingJobType.ACTIVATE && !usableActiveVersion) {
            throw new ProcessingStageCompletionException(job.jobId(), job.jobType());
        }
    }
}
