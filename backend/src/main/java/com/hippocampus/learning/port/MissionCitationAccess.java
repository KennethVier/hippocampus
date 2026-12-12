package com.hippocampus.learning.port;

import java.io.OutputStream;
import java.util.UUID;
import java.util.function.Consumer;

@FunctionalInterface
public interface MissionCitationAccess {
    record Source(String mediaType, Consumer<OutputStream> write) {}
    Source open(UUID mission, UUID activity, UUID reference);
}
