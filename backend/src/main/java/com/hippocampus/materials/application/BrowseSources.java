package com.hippocampus.materials.application;

import java.io.OutputStream;
import java.util.List;
import java.util.UUID;
import java.util.Optional;
import com.hippocampus.learning.application.GetStudyMissionUseCase;
import org.springframework.transaction.annotation.Transactional;
import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.materials.port.BinaryObjectStore;
import com.hippocampus.materials.port.SourceBrowser;
import com.hippocampus.materials.port.SourceReferenceRepository;

public class BrowseSources {
    private final Optional<GetStudyMissionUseCase> missions;
    private final CurrentUser user;
    private final SourceBrowser browser;
    private final Optional<BinaryObjectStore> storage;
    private final SourceReferenceRepository references;

    public BrowseSources(CurrentUser user, SourceBrowser browser, Optional<BinaryObjectStore> storage, SourceReferenceRepository references,
                         Optional<GetStudyMissionUseCase> missions) {
        this.missions = missions;
        this.user = user;
        this.browser = browser;
        this.storage = storage;
        this.references = references;
    }

    public record Mappings(List<SourceBrowser.Mapping> items) {}
    public record Version(UUID id, int number, String mediaType, boolean text, boolean figures, List<UUID> selectable) {}

    public Mappings mappings(UUID topic) {
        return new Mappings(browser.mappings(user.authenticatedUser().userId(), topic));
    }

    public Version version(UUID material, UUID version) {
        UUID owner = user.authenticatedUser().userId();
        var row = browser.version(owner, material, version).orElseThrow(MaterialFailures::notFound);
        return new Version(row.id(), row.number(), storage.isPresent() ? row.mediaType() : null, row.text(), row.figures(),
                browser.selectable(owner, material, version));
    }

    @Transactional
    public void associate(UUID topic, UUID material, UUID version, UUID node) {
        if (!browser.associate(user.authenticatedUser().userId(), topic, material, version, node)) {
            throw MaterialFailures.notFound();
        }
    }

    public record File(String mediaType, java.util.function.Consumer<OutputStream> write) {}

    public File original(UUID material, UUID version) {
        var key = browser.original(user.authenticatedUser().userId(), material, version).orElseThrow(MaterialFailures::notFound);
        var store = storage.orElseThrow(MaterialFailures::notFound);
        return new File(key.mediaType(), destination -> store.get(key.key(), destination));
    }

    public File citation(UUID mission, UUID activity, UUID reference) {
        var current = missions.orElseThrow(MaterialFailures::notFound).execute(mission).currentActivity();
        if (current == null || !activity.equals(current.id())
                || ("VISUAL".equals(current.type()) && !"COMPLETED".equals(current.status()))
                || current.sources().stream().noneMatch(s -> reference.equals(s.sourceReferenceId()))) {
            throw MaterialFailures.notFound();
        }
        UUID owner = user.authenticatedUser().userId();
        if (!browser.canOpenCitation(owner, mission, activity, reference)) throw MaterialFailures.notFound();
        var source = references.resolveAuthorized(owner, reference)
                .orElseThrow(MaterialFailures::notFound);
        return original(source.materialId(), source.materialVersionId());
    }
}
