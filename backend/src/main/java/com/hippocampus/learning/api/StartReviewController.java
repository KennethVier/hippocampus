package com.hippocampus.learning.api;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hippocampus.learning.application.StartReviewUseCase;

@RestController
@ConditionalOnBean(StartReviewUseCase.class)
public class StartReviewController {
    private final StartReviewUseCase startReview;

    public StartReviewController(StartReviewUseCase startReview) {
        this.startReview = startReview;
    }

    @PostMapping("/api/reviews/{reviewId}/start")
    StartReviewResponse start(@PathVariable UUID reviewId) {
        return new StartReviewResponse(startReview.execute(reviewId));
    }

    public record StartReviewResponse(UUID missionId) {}
}
