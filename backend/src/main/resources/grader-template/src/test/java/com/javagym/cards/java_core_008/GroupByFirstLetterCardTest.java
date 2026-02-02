package com.javagym.cards.java_core_008;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroupByFirstLetterCardTest {

  @Test
  void throwsOnNullList() {
    assertThrows(IllegalArgumentException.class, () -> GroupByFirstLetterCard.groupByFirstLetter(null));
  }

  @Test
  void ignoresNullOrBlankWords() {
    List<String> words = new ArrayList<>();
    words.add(null);
    words.add(" ");
    words.add("\t");
    Map<Character, List<String>> out = GroupByFirstLetterCard.groupByFirstLetter(words);
    assertTrue(out.isEmpty());
  }

  @Test
  void trimsAndGroupsByLowercaseFirstLetter() {
    Map<Character, List<String>> out = GroupByFirstLetterCard.groupByFirstLetter(List.of(" Apple", "apricot ", " Banana", "boat"));
    assertEquals(List.of("Apple", "apricot"), out.get('a'));
    assertEquals(List.of("Banana", "boat"), out.get('b'));
  }

  @Test
  void returnedMapIsUnmodifiable() {
    Map<Character, List<String>> out = GroupByFirstLetterCard.groupByFirstLetter(List.of("a"));
    assertThrows(UnsupportedOperationException.class, () -> out.put('x', List.of("x")));
  }

  @Test
  void returnedListsAreUnmodifiable() {
    Map<Character, List<String>> out = GroupByFirstLetterCard.groupByFirstLetter(List.of("a", "again"));
    assertThrows(UnsupportedOperationException.class, () -> out.get('a').add("x"));
  }
}
