package com.javagym.cards.java_core_004;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ClampIntCardTest {

  @Test
  void throwsWhenMinGreaterThanMax() {
    assertThrows(IllegalArgumentException.class, () -> ClampIntCard.clamp(0, 10, 9));
  }

  @Test
  void returnsMinWhenBelowRange() {
    assertEquals(5, ClampIntCard.clamp(4, 5, 10));
  }

  @Test
  void returnsMaxWhenAboveRange() {
    assertEquals(10, ClampIntCard.clamp(11, 5, 10));
  }

  @Test
  void returnsValueWhenInRange() {
    assertEquals(7, ClampIntCard.clamp(7, 5, 10));
  }

  @Test
  void supportsMinEqualsMax() {
    assertEquals(3, ClampIntCard.clamp(2, 3, 3));
    assertEquals(3, ClampIntCard.clamp(3, 3, 3));
    assertEquals(3, ClampIntCard.clamp(4, 3, 3));
  }
}

