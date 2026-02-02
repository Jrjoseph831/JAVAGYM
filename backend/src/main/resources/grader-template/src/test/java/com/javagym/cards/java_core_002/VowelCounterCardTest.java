package com.javagym.cards.java_core_002;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VowelCounterCardTest {

  @Test
  void countsVowelsCaseInsensitive() {
    assertEquals(4, VowelCounterCard.countVowels("Hello AI"));
  }

  @Test
  void countsOnlyVowels() {
    assertEquals(5, VowelCounterCard.countVowels("aeiou"));
  }

  @Test
  void countsZeroWhenNoVowels() {
    assertEquals(0, VowelCounterCard.countVowels("bcdfg"));
  }

  @Test
  void emptyStringReturnsZero() {
    assertEquals(0, VowelCounterCard.countVowels(""));
  }

  @Test
  void countsVowelsAcrossWhitespace() {
    assertEquals(3, VowelCounterCard.countVowels("a e\ni"));
  }

  @Test
  void nullInputThrows() {
    assertThrows(IllegalArgumentException.class, () -> VowelCounterCard.countVowels(null));
  }
}
