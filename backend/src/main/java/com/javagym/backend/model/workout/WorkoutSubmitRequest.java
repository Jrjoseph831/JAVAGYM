package com.javagym.backend.model.workout;

import com.javagym.backend.model.GradeRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record WorkoutSubmitRequest(
    @NotBlank String sectionId,
    @NotBlank String packId,
    @NotBlank String cardId,
    @NotEmpty @Valid List<GradeRequest.FileSubmission> files,
    @NotNull Long elapsedMs) {}

