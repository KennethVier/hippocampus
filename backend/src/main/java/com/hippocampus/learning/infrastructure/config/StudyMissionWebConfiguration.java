package com.hippocampus.learning.infrastructure.config;
import com.hippocampus.learning.api.StudentWorkspaceController;
import com.hippocampus.learning.application.ReadStudentWorkspace;
import com.hippocampus.learning.infrastructure.persistence.JdbcStudentWorkspace;
import com.hippocampus.identity.port.CurrentUser;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.learning.api.StudyMissionStartController;
import com.hippocampus.learning.application.MaterializeLearningActivityUseCase;
import com.hippocampus.learning.application.StartStudyMissionUseCase;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;

import com.hippocampus.learning.api.ActivityResponseController;
import com.hippocampus.learning.api.StartReviewController;
import com.hippocampus.learning.api.StudyMissionContinuationController;
import com.hippocampus.learning.api.StudyMissionController;
import com.hippocampus.learning.api.StudyMissionReadController;
import com.hippocampus.learning.application.ChangeStudyMissionStatusUseCase;
import com.hippocampus.learning.application.ContinueStudyMissionUseCase;
import com.hippocampus.learning.application.GetStudyMissionUseCase;
import com.hippocampus.learning.application.SubmitActivityResponseUseCase;
import com.hippocampus.learning.application.StartReviewUseCase;

@AutoConfiguration(after = StudyMissionApplicationConfiguration.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class StudyMissionWebConfiguration {
    @Bean
    @ConditionalOnBean({StartStudyMissionUseCase.class, JdbcClient.class})
    ReadStudentWorkspace studentWorkspace(CurrentUser user, JdbcClient jdbc, StartStudyMissionUseCase start) {
        return new ReadStudentWorkspace(user, new JdbcStudentWorkspace(jdbc), start);
    }

    @Bean
    @ConditionalOnBean(ReadStudentWorkspace.class)
    StudentWorkspaceController workspaceEndpoint(ReadStudentWorkspace workspace) {
        return new StudentWorkspaceController(workspace);
    }

    @Bean
    @ConditionalOnBean(MaterializeLearningActivityUseCase.class)
    @ConditionalOnMissingBean(StudyMissionStartController.class)
    StudyMissionStartController startMissionEndpoint(
            StartStudyMissionUseCase start,
            MaterializeLearningActivityUseCase materialize) {
        return new StudyMissionStartController(start, materialize);
    }

    @Bean
    @ConditionalOnBean(StartReviewUseCase.class)
    @ConditionalOnMissingBean(StartReviewController.class)
    StartReviewController startReviewEndpoint(StartReviewUseCase startReview) {
        return new StartReviewController(startReview);
    }

    @Bean
    @ConditionalOnBean(GetStudyMissionUseCase.class)
    @ConditionalOnMissingBean(StudyMissionReadController.class)
    StudyMissionReadController studyMissionReadEndpoint(GetStudyMissionUseCase query) {
        return new StudyMissionReadController(query);
    }

    @Bean
    @ConditionalOnBean(SubmitActivityResponseUseCase.class)
    @ConditionalOnMissingBean(ActivityResponseController.class)
    ActivityResponseController studyMissionResponseEndpoint(SubmitActivityResponseUseCase submission) {
        return new ActivityResponseController(submission);
    }

    @Bean
    @ConditionalOnBean(ContinueStudyMissionUseCase.class)
    @ConditionalOnMissingBean(StudyMissionContinuationController.class)
    StudyMissionContinuationController studyMissionContinuationEndpoint(ContinueStudyMissionUseCase continuation) {
        return new StudyMissionContinuationController(continuation);
    }

    @Bean
    @ConditionalOnBean(ChangeStudyMissionStatusUseCase.class)
    @ConditionalOnMissingBean(StudyMissionController.class)
    StudyMissionController studyMissionLifecycleEndpoint(ChangeStudyMissionStatusUseCase lifecycle) {
        return new StudyMissionController(lifecycle);
    }
}
