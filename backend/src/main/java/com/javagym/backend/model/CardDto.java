package com.javagym.backend.model;

import java.util.List;

public record CardDto(
    String cardId,
    String title,
    String description,
    String exampleSnippet,
    List<StarterFile> starterFiles,
    DrillConfig drill,
    String testClass,
    DrillRules rules) {

  public record StarterFile(String path, String content) {}

  public record DrillConfig(
      String strictness,
      Double similarityThreshold) {}

  public record DrillRules(
      List<List<String>> requiredAny,
      List<String> requiredAll,
      List<String> forbidden,
      DrillRuleNotes notes) {}

  public record DrillRuleNotes(
      String requiredAny,
      String requiredAll,
      String forbidden) {}
}
