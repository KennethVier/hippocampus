package com.hippocampus.learning.port;

import java.util.Optional;
import java.util.UUID;

/** The exact figure bound to an owned current identification activity. */
public interface MissionFigureRepository {
    /** Resolve metadata only while the original bytes are readable and match the stored digest. */
    Optional<Figure> findVerified(UUID owner, UUID mission, UUID activity);
    /** Hold the current figure and citation scope until the caller commits the activity or evidence. */
    boolean lockAuthorized(UUID owner, UUID mission, UUID activity);
    Optional<Image> read(UUID owner, UUID mission, UUID activity, UUID reference);

    record Figure(UUID sourceReferenceId, String materialTitle, int page, String caption) {}
    record Image(String mediaType, byte[] bytes) {}
}
