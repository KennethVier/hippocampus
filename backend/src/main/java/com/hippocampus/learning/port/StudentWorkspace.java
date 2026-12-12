package com.hippocampus.learning.port;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface StudentWorkspace {
    record Practice(String objective, String activity, String outcome) {}
    record Opportunity(String topicName, String reason, Instant eligibleAt) {}
    java.util.Optional<UUID> completedTopic(UUID owner, UUID mission);
    List<Practice> practice(UUID owner, UUID mission);
    List<Opportunity> opportunities(UUID owner, UUID topic, boolean pendingOnly);
    record Topic(UUID id, String name, String description, UUID subjectId, String subjectName, Instant studiedAt) {}
    record Mission(UUID id, UUID topicId, String name, String status, boolean review) {}
    List<Topic> topics(UUID owner, UUID topic);
    List<Mission> current(UUID owner, UUID topic);
    boolean lockTopic(UUID owner, UUID topic);
}
