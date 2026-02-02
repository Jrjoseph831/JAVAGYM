package com.javagym.backend.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

public record GradeRequest(
    @NotBlank String cardId,
    @NotEmpty
    @Valid List<FileSubmission> files,
    @NotNull Long elapsedMs) {

  public record FileSubmission(@NotBlank String path, @NotNull String content) {}
}
