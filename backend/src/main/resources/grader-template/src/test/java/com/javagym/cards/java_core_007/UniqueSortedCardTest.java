package com.javagym.cards.java_core_007;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UniqueSortedCardTest {

  @Test
  void throwsOnNullList() {
    assertThrows(IllegalArgumentException.class, () -> UniqueSortedCard.uniqueSorted(null));
  }

  @Test
  void returnsEmptyForEmptyInput() {
    assertEquals(List.of(), UniqueSortedCard.uniqueSorted(List.of()));
  }

  @Test
  void removesDuplicatesAndSortsAscending() {
    assertEquals(List.of(1, 2, 3, 4), UniqueSortedCard.uniqueSorted(List.of(3, 2, 4, 2, 1, 3)));
  }

  @Test
  void supportsNegativeNumbers() {
    assertEquals(List.of(-2, -1, 0, 2), UniqueSortedCard.uniqueSorted(List.of(0, -1, -2, 2, 0)));
  }

  @Test
  void returnedListIsUnmodifiable() {
    List<Integer> out = UniqueSortedCard.uniqueSorted(List.of(2, 1, 1));
    assertThrows(UnsupportedOperationException.class, () -> out.add(3));
  }
}

