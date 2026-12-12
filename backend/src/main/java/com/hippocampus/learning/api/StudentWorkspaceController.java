package com.hippocampus.learning.api;

import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.web.bind.annotation.*;
import com.hippocampus.learning.application.ReadStudentWorkspace;

@RestController
@ConditionalOnBean(ReadStudentWorkspace.class)
public class StudentWorkspaceController {
    private final ReadStudentWorkspace workspace;

    public StudentWorkspaceController(ReadStudentWorkspace workspace) {
        this.workspace = workspace;
    }

    @GetMapping("/api/study-workspace")
    ReadStudentWorkspace.Result read(@RequestParam(required = false) UUID topicId) {
        return workspace.read(topicId);
    }

    @GetMapping("/api/study-missions/{missionId}/summary")
    ReadStudentWorkspace.Summary summary(@PathVariable UUID missionId) {
        return workspace.summary(missionId);
    }

    record Launch(@NotBlank @Size(max=2000) String objective, @Min(1) @Max(1440) int minutes,
                  @NotNull UUID materialId, @NotNull UUID versionId, UUID documentNodeId) {}
    record Started(UUID missionId) {}

    @PostMapping("/api/topics/{topicId}/study-mission")
    Started launch(@PathVariable UUID topicId, @Valid @RequestBody Launch input) {
        return new Started(workspace.launch(topicId, input.objective(), input.minutes(),
                input.materialId(), input.versionId(), input.documentNodeId()));
    }
}
