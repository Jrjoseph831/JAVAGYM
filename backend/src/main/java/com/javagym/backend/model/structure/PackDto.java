package com.javagym.backend.model.structure;

import java.util.List;

public record PackDto(
    String packId,
    String sectionId,
    String title,
    String description,
    int order,
    List<String> cardIds,
    int finisherCount,
    int targetSeconds) {}
