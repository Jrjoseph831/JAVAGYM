package com.javagym.backend.model.progress;

import java.util.List;
import java.util.Map;

public record ProgressState(Active active, Map<String, SectionProgress> sections) {

  public record Active(String sectionId, String packId, String mode, int cardIndex) {}

  public record SectionProgress(
      Map<String, PackProgress> packs, SectionTestProgress sectionTest) {}

  public record PackProgress(
      String status,
      int currentCardIndex,
      List<String> passedCardIds,
      int finisherNeeded,
      int finisherPasses,
      List<String> finisherQueue,
      int finisherPointer,
      boolean finisherActive,
      int attempts,
      int fails,
      long bestMs,
      long totalMs,
      Map<String, CardStats> cardStats) {}

  public record CardStats(int attempts, int fails, long fastestMs, String lastResult) {}

  public record SectionTestProgress(
      String status,
      List<String> queue,
      int queueIndex,
      List<String> remedialQueue,
      int remedialIndex,
      List<String> lastFailedCardIds) {}
}
