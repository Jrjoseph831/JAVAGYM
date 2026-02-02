package com.javagym.cards.java_core_005;

public final class SafeParseIntCard {
  public static int parseOrDefault(String s, int defaultValue) {
    if (s == null) {
      return defaultValue;
    }
    String trimmed = s.trim();
    if (trimmed.isEmpty()) {
      return defaultValue;
    }
    try {
      return Integer.parseInt(trimmed);
    } catch (NumberFormatException e) {
      return defaultValue;
    }
  }
}

