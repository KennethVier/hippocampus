package com.hippocampus.progress.api;

import java.util.List;

import org.springframework.context.annotation.Lazy;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hippocampus.progress.application.GetProgressUseCase;
import com.hippocampus.progress.application.GetProgressUseCase.Observation;

@RestController
@Lazy
public class ProgressController {
    private final GetProgressUseCase progress;

    public ProgressController(GetProgressUseCase progress) {
        this.progress = progress;
    }

    @GetMapping("/api/progress")
    List<Observation> getProgress() {
        return progress.execute();
    }
}
