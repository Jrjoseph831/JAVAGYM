package com.javagym.cards.java_core_002;

import java.util.*;

public final class VowelCounterCard {
  public static int countVowels(String input) {
    if (input == null) {
      throw new IllegalArgumentException("input must not be null");
    }

    int count = 0;
    for (int i = 0; i < input.length(); i++) {
      char c = Character.toLowerCase(input.charAt(i));
      if (c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u') {
        count++;
      }
    }
    return count;
  }
}
