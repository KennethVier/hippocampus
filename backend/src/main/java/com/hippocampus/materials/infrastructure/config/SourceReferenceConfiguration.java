package com.hippocampus.materials.infrastructure.config;
import com.hippocampus.materials.api.SourceBrowserController;
import com.hippocampus.materials.application.BrowseSources;
import com.hippocampus.materials.infrastructure.persistence.JdbcSourceBrowser;

import com.hippocampus.learning.port.MissionFigureRepository;
import com.hippocampus.learning.port.MissionCitationAccess;
import com.hippocampus.materials.infrastructure.persistence.JdbcMissionFigureRepository;
import com.hippocampus.materials.port.BinaryObjectStore;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.jdbc.autoconfigure.JdbcClientAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;

import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.learning.port.StudyMissionSourcePresentationRepository;
import com.hippocampus.materials.application.CreateSourceReferences;
import com.hippocampus.materials.application.ResolveSourceReference;
import com.hippocampus.materials.infrastructure.persistence.AuthorizedStudyMissionSourcePresentationRepository;
import com.hippocampus.materials.infrastructure.persistence.JdbcSourceReferenceRepository;
import com.hippocampus.materials.port.SourceReferenceRepository;

@AutoConfiguration(
        after = JdbcClientAutoConfiguration.class,
        afterName = "com.hippocampus.materials.infrastructure.config.MaterialManagementPersistenceConfiguration")
@ConditionalOnBean({JdbcClient.class, CurrentUser.class})
public class SourceReferenceConfiguration {
    @Bean
    BrowseSources browseSources(CurrentUser user, JdbcClient jdbc, java.util.Optional<BinaryObjectStore> store,
            SourceReferenceRepository references) {
        return new BrowseSources(user, new JdbcSourceBrowser(jdbc), store, references);
    }

    @Bean
    MissionCitationAccess missionCitationAccess(BrowseSources sources) {
        return (mission, activity, reference) -> {
            var file = sources.citation(mission, activity, reference);
            return new MissionCitationAccess.Source(file.mediaType(), file.write());
        };
    }

    @Bean
    @ConditionalOnBean(BrowseSources.class)
    SourceBrowserController sourceBrowserEndpoint(BrowseSources sources) {
        return new SourceBrowserController(sources);
    }

    @Bean
    SourceReferenceRepository sourceReferenceRepository(JdbcClient jdbc) {
        return new JdbcSourceReferenceRepository(jdbc);
    }

    @Bean
    CreateSourceReferences createSourceReferences(CurrentUser currentUser, SourceReferenceRepository references) {
        return new CreateSourceReferences(currentUser, references);
    }

    @Bean
    ResolveSourceReference resolveSourceReference(CurrentUser currentUser, SourceReferenceRepository references) {
        return new ResolveSourceReference(currentUser, references);
    }

    @Bean
    @ConditionalOnBean(BinaryObjectStore.class)
    MissionFigureRepository missionFigures(JdbcClient jdbc,
            BinaryObjectStore storage) {
        return new JdbcMissionFigureRepository(jdbc, storage);
    }

    @Bean
    StudyMissionSourcePresentationRepository studyMissionSourcePresentationRepository(JdbcClient jdbc) {
        return new AuthorizedStudyMissionSourcePresentationRepository(jdbc);
    }
}
