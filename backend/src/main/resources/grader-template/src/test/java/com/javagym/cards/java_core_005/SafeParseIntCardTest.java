package com.javagym.cards.java_core_005;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SafeParseIntCardTest {

  @Test
  void returnsDefaultForNull() {
    assertEquals(7, SafeParseIntCard.parseOrDefault(null, 7));
  }

  @Test
  void returnsDefaultForBlank() {
    assertEquals(7, SafeParseIntCard.parseOrDefault("   ", 7));
  }

  @Test
  void trimsInputBeforeParsing() {
    assertEquals(42, SafeParseIntCard.parseOrDefault("  42  ", 7));
  }

  @Test
  void supportsLeadingPlusOrMinus() {
    assertEquals(12, SafeParseIntCard.parseOrDefault("+12", 0));
    assertEquals(-12, SafeParseIntCard.parseOrDefault("-12", 0));
  }

  @Test
  void rejectsDecimals() {
    assertEquals(7, SafeParseIntCard.parseOrDefault("12.0", 7));
    assertEquals(7, SafeParseIntCard.parseOrDefault("-1.5", 7));
  }

  @Test
  void returnsDefaultForNonNumericOrOverflow() {
    assertEquals(7, SafeParseIntCard.parseOrDefault("nope", 7));
    assertEquals(7, SafeParseIntCard.parseOrDefault("999999999999999999", 7));
  }
}

