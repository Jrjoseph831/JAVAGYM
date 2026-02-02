package com.javagym.cards.java_core_009;

import java.util.Comparator;
import java.util.List;

public final class TopNCard {
  public static List<Integer> topN(List<Integer> numbers, int n) {
    if (numbers == null || n < 0) {
      throw new IllegalArgumentException("invalid inputs");
    }
    return numbers.stream()
        .sorted(Comparator.reverseOrder())
        .limit(n)
        .toList();
  }
}

