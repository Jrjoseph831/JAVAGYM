package com.javagym.cards.java_core_003;

import java.util.ArrayList;
import java.util.List;

public final class MultipleFilterCard {
  public static List<Integer> filterMultiples(List<Integer> numbers, int divisor) {
    if (numbers == null || divisor == 0) {
      throw new IllegalArgumentException("invalid inputs");
    }

    List<Integer> out = new ArrayList<>();
    for (Integer n : numbers) {
      if (n % divisor == 0) {
        out.add(n);
      }
    }

    return List.copyOf(out);
  }
}
