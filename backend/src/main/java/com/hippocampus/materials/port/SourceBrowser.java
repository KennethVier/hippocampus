package com.hippocampus.materials.port;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SourceBrowser {
    record Mapping(UUID materialId, UUID versionId, String title, String status, UUID documentNodeId, String section, boolean available) {}
    record Version(UUID id, int number, String mediaType, boolean text, boolean figures) {}
    List<UUID> selectable(UUID owner, UUID material, UUID version);
    boolean canOpenCitation(UUID owner, UUID mission, UUID activity, UUID reference);
    List<Mapping> mappings(UUID owner, UUID topic);
    Optional<Version> version(UUID owner, UUID material, UUID version);
    record Original(BinaryObjectKey key, String mediaType) {}
    Optional<Original> original(UUID owner, UUID material, UUID version);
    boolean associate(UUID owner, UUID topic, UUID material, UUID version, UUID node);
}
