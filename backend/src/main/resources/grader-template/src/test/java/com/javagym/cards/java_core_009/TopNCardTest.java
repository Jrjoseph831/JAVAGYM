package com.javagym.cards.java_core_009;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TopNCardTest {

  @Test
  void throwsOnNullListOrNegativeN() {
    assertThrows(IllegalArgumentException.class, () -> TopNCard.topN(null, 1));
    assertThrows(IllegalArgumentException.class, () -> TopNCard.topN(List.of(1), -1));
  }

  @Test
  void returnsEmptyWhenNIsZero() {
    assertEquals(List.of(), TopNCard.topN(List.of(1, 2, 3), 0));
  }

  @Test
  void returnsTopNLargestDescending() {
    assertEquals(List.of(9, 5, 3), TopNCard.topN(List.of(2, 9, 1, 5, 3), 3));
  }

  @Test
  void returnsAllWhenNGreaterThanSize() {
    assertEquals(List.of(3, 2, 1), TopNCard.topN(List.of(1, 2, 3), 10));
  }

  @Test
  void returnedListIsUnmodifiable() {
    List<Integer> out = TopNCard.topN(List.of(1, 2, 3), 2);
    assertThrows(UnsupportedOperationException.class, () -> out.add(4));
  }
}
