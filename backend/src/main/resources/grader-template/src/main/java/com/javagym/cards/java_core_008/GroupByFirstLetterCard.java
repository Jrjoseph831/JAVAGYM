package com.javagym.cards.java_core_008;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class GroupByFirstLetterCard {
  public static Map<Character, List<String>> groupByFirstLetter(List<String> words) {
    if (words == null) {
      throw new IllegalArgumentException("words must not be null");
    }

    Map<Character, List<String>> out = new HashMap<>();
    for (String word : words) {
      if (word == null) {
        continue;
      }
      String trimmed = word.trim();
      if (trimmed.isEmpty()) {
        continue;
      }
      char key = Character.toLowerCase(trimmed.charAt(0));
      out.computeIfAbsent(key, ignored -> new ArrayList<>()).add(trimmed);
    }

    Map<Character, List<String>> frozen = new HashMap<>();
    for (Map.Entry<Character, List<String>> entry : out.entrySet()) {
      frozen.put(entry.getKey(), List.copyOf(entry.getValue()));
    }
    return Map.copyOf(frozen);
  }
}

