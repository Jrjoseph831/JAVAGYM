package com.javagym.cards.java_core_006;

import java.util.ArrayList;
import java.util.List;

public final class StringJoinCard {
  public static String joinNonBlank(List<String> parts, String delimiter) {
    if (parts == null || delimiter == null) {
      throw new IllegalArgumentException("invalid inputs");
    }

    List<String> cleaned = new ArrayList<>();
    for (String part : parts) {
      if (part == null) {
        continue;
      }
      String trimmed = part.trim();
      if (trimmed.isEmpty()) {
        continue;
      }
      cleaned.add(trimmed);
    }

    return String.join(delimiter, cleaned);
  }
}

