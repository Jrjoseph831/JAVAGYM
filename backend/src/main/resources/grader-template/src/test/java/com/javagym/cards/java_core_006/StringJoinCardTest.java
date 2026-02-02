package com.javagym.cards.java_core_006;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class StringJoinCardTest {

  @Test
  void throwsOnNullInputs() {
    assertThrows(IllegalArgumentException.class, () -> StringJoinCard.joinNonBlank(null, ","));
    assertThrows(IllegalArgumentException.class, () -> StringJoinCard.joinNonBlank(List.of("a"), null));
  }

  @Test
  void joinsNonBlankParts() {
    assertEquals("a,b,c", StringJoinCard.joinNonBlank(List.of("a", "b", "c"), ","));
  }

  @Test
  void trimsAndSkipsNullOrBlankParts() {
    List<String> parts = new ArrayList<>();
    parts.add(" a ");
    parts.add(null);
    parts.add("   ");
    parts.add("b ");
    assertEquals("a|b", StringJoinCard.joinNonBlank(parts, "|"));
  }

  @Test
  void returnsEmptyStringWhenNothingRemains() {
    List<String> parts = new ArrayList<>();
    parts.add(null);
    parts.add(" ");
    parts.add("\t");
    assertEquals("", StringJoinCard.joinNonBlank(parts, ","));
  }

  @Test
  void preservesOriginalOrder() {
    assertEquals("x-y-z", StringJoinCard.joinNonBlank(List.of("x", "y", "z"), "-"));
  }
}
