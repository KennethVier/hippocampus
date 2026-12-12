package com.hippocampus.learning.application;

import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import com.hippocampus.identity.port.CurrentUser;
import com.hippocampus.learning.port.StudentWorkspace;
import com.hippocampus.learning.domain.StudyMissionGroundingMode;

public class ReadStudentWorkspace {
    private final CurrentUser user;
    private final StudentWorkspace workspace;
    private final StartStudyMissionUseCase start;

    public ReadStudentWorkspace(CurrentUser user, StudentWorkspace workspace, StartStudyMissionUseCase start) {
        this.user = user;
        this.workspace = workspace;
        this.start = start;
    }

    public record Summary(UUID topicId, List<StudentWorkspace.Practice> practice, List<StudentWorkspace.Opportunity> reviews) {}

    @Transactional(readOnly = true)
    public Summary summary(UUID mission) {
        UUID owner = user.authenticatedUser().userId();
        UUID topic = workspace.completedTopic(owner, mission).orElseThrow(TopicFailures::notFound);
        return new Summary(topic, workspace.practice(owner, mission), workspace.opportunities(owner, topic, false));
    }

    public record Result(List<StudentWorkspace.Topic> topics, List<StudentWorkspace.Mission> missions,
                         List<StudentWorkspace.Opportunity> upcoming) {}

    @Transactional(readOnly = true)
    public Result read(UUID topic) {
        UUID owner = user.authenticatedUser().userId();
        var topics = workspace.topics(owner, topic);
        if (topic != null && topics.isEmpty()) throw TopicFailures.notFound();
        return new Result(topics, workspace.current(owner, topic), workspace.opportunities(owner, topic, true));
    }

    // Serialize launches from two tabs, including retries after a lost creation response.
    @Transactional
    public UUID launch(UUID topic, String objective, int minutes, UUID material, UUID version, UUID node) {
        UUID owner = user.authenticatedUser().userId();
        if (!workspace.lockTopic(owner, topic)) throw TopicFailures.notFound();
        var active = workspace.current(owner, topic);
        if (!active.isEmpty()) return active.getFirst().id();
        var mission = start.execute(new StartStudyMissionUseCase.Command(
                topic, null, objective, minutes, StudyMissionGroundingMode.STRICT_SOURCE,
                List.of(new StartStudyMissionUseCase.SelectedSourceScope(material, node)))).mission();
        // Roll back the launch if the active version changed after the student selected it.
        if (mission.materials().stream().noneMatch(scope -> scope.materialVersionId().equals(version))) {
            throw StartStudyMissionUseCase.sourceNotFound();
        }
        return mission.id();
    }
}
