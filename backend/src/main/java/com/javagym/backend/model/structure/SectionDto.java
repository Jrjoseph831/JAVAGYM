package com.javagym.backend.model.structure;

public record SectionDto(
    String sectionId,
    String title,
    int order,
    String description) {}
