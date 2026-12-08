package com.hippocampus.learning.api;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import com.hippocampus.learning.application.MaterializeLearningActivityUseCase;
import com.hippocampus.learning.application.StartStudyMissionUseCase;

@RestController
@ConditionalOnBean(MaterializeLearningActivityUseCase.class)
public class StudyMissionStartController {
    private final StartStudyMissionUseCase start;
    private final MaterializeLearningActivityUseCase materialize;

    public StudyMissionStartController(StartStudyMissionUseCase start, MaterializeLearningActivityUseCase materialize) {
        this.start = start;
        this.materialize = materialize;
    }

    @PostMapping("/api/study-missions")
    @ResponseStatus(HttpStatus.CREATED)
    Started create(@Valid @RequestBody Request request) {
        return new Started(start.createMission(request.topicId(), request.subtopicId(), request.learningObjectiveText(),
                request.availableTimeMinutes(), request.groundingMode(), request.sourceScopes().stream()
                    .map(s -> new StartStudyMissionUseCase.SelectedSourceScope(s.materialId(), s.documentNodeId())).toList(),
                request.visualIdentificationRequired(), request.identificationTarget()));
    }

    @PostMapping("/api/study-missions/{missionId}/prepare")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void prepare(@PathVariable UUID missionId) {
        start.prepareOpening(missionId, materialize);
    }

    record Started(UUID missionId) {}
    record Scope(@NotNull UUID materialId, UUID documentNodeId) {}
    record Request(@NotNull UUID topicId, UUID subtopicId, @NotBlank @Size(max = 2000) String learningObjectiveText,
            @Min(1) @Max(1440) int availableTimeMinutes, @NotBlank String groundingMode,
            @NotNull @Size(max = 50) List<@NotNull @Valid Scope> sourceScopes, boolean visualIdentificationRequired,
            @Size(max = 160) String identificationTarget) {}
}
