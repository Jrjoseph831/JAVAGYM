package com.javagym.backend.model.workout;

import com.javagym.backend.model.GradeResponse;
import com.javagym.backend.model.CardDto;

public record WorkoutResponse(
    WorkoutStateDto state,
    CardDto card,
    GradeResponse grade,
    String uiEvent) {}
