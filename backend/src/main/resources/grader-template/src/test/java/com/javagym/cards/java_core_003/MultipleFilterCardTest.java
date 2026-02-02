package com.javagym.cards.java_core_003;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MultipleFilterCardTest {

  @Test
  void filtersMultiplesOfDivisor() {
    List<Integer> result = MultipleFilterCard.filterMultiples(List.of(2, 3, 4, 6), 2);
    assertEquals(List.of(2, 4, 6), result);
  }

  @Test
  void supportsNegativeDivisor() {
    List<Integer> result = MultipleFilterCard.filterMultiples(List.of(-6, -4, -3, -2, 0, 2, 3, 4, 6), -2);
    assertEquals(List.of(-6, -4, -2, 0, 2, 4, 6), result);
  }

  @Test
  void emptyListReturnsEmpty() {
    assertEquals(List.of(), MultipleFilterCard.filterMultiples(List.of(), 3));
  }

  @Test
  void divisorOneReturnsAllElements() {
    assertEquals(List.of(1, 2, 3), MultipleFilterCard.filterMultiples(List.of(1, 2, 3), 1));
  }

  @Test
  void throwsOnNullsOrZero() {
    assertThrows(IllegalArgumentException.class, () -> MultipleFilterCard.filterMultiples(null, 3));
    assertThrows(IllegalArgumentException.class, () -> MultipleFilterCard.filterMultiples(List.of(1), 0));
  }

  @Test
  void returnedListIsUnmodifiable() {
    List<Integer> result = MultipleFilterCard.filterMultiples(List.of(2, 3, 4, 6), 2);
    assertThrows(UnsupportedOperationException.class, () -> result.add(8));
  }
}
