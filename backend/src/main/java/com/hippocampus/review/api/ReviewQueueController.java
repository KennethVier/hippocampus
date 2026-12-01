package com.hippocampus.review.api;

import java.util.List;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hippocampus.review.application.ReviewQueueUseCase;
import com.hippocampus.review.application.ReviewQueueUseCase.QueueItem;
import com.hippocampus.review.application.ReviewQueueUseCase.RecoveryItem;

@RestController
@ConditionalOnBean(ReviewQueueUseCase.class)
public class ReviewQueueController {
    private final ReviewQueueUseCase queue;

    public ReviewQueueController(ReviewQueueUseCase queue) {
        this.queue = queue;
    }

    @GetMapping("/api/reviews")
    List<QueueItem> listDue() {
        return queue.listDue();
    }

    @PostMapping("/api/reviews/refresh")
    List<QueueItem> refresh() {
        return queue.refresh();
    }

    @GetMapping("/api/reviews/recovery")
    List<RecoveryItem> recoverable() {
        return queue.findAwaitingPreparation();
    }
}
