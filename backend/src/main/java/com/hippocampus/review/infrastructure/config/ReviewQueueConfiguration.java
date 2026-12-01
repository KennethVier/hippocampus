package com.hippocampus.review.infrastructure.config;

import java.time.Clock;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.progress.port.ReviewEvidenceHistory;
import com.hippocampus.review.api.ReviewQueueController;
import com.hippocampus.review.application.ReviewQueueUseCase;
import com.hippocampus.review.port.ReviewRepository;

@AutoConfiguration(afterName = "com.hippocampus.learning.infrastructure.config.StudyMissionApplicationConfiguration")
@ConditionalOnBean({CurrentUser.class, ReviewRepository.class, ReviewEvidenceHistory.class, Clock.class, JdbcClient.class})
public class ReviewQueueConfiguration {
    @Bean
    ReviewQueueUseCase reviewQueueUseCase(CurrentUser currentUser, ReviewRepository reviews,
            ReviewEvidenceHistory evidence, Clock clock) {
        return new ReviewQueueUseCase(currentUser, reviews, evidence, clock);
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnMissingBean(ReviewQueueController.class)
    ReviewQueueController reviewQueueController(ReviewQueueUseCase queue) {
        return new ReviewQueueController(queue);
    }
}
