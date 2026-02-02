package com.javagym.cards.java_core_007;

import java.util.List;

public final class UniqueSortedCard {
  public static List<Integer> uniqueSorted(List<Integer> numbers) {
    if (numbers == null) {
      throw new IllegalArgumentException("numbers must not be null");
    }
    return numbers.stream().distinct().sorted().toList();
  }
}

