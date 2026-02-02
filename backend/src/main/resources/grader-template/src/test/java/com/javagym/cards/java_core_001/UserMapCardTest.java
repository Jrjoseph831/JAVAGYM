package com.javagym.cards.java_core_001;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

class UserMapCardTest {

  @Test
  void emptyListReturnsEmptyUnmodifiableMap() {
    Map<UUID, UserMapCard.User> map = UserMapCard.toUserMap(List.of());
    assertFalse(map.containsKey(UUID.randomUUID()));
    assertThrows(
        UnsupportedOperationException.class,
        () -> map.put(UUID.randomUUID(), new UserMapCard.User(UUID.randomUUID(), "email")));
  }

  @Test
  void singleUserIsMappedById() {
    UUID id = UUID.randomUUID();
    UserMapCard.User user = new UserMapCard.User(id, "user@example.com");
    Map<UUID, UserMapCard.User> map = UserMapCard.toUserMap(List.of(user));
    assertEquals(user, map.get(id));
  }

  @Test
  void duplicateIdsKeepLastUser() {
    UUID id = UUID.randomUUID();
    UserMapCard.User first = new UserMapCard.User(id, "first@example.com");
    UserMapCard.User last = new UserMapCard.User(id, "last@example.com");
    Map<UUID, UserMapCard.User> map = UserMapCard.toUserMap(List.of(first, last));
    assertEquals(last, map.get(id));
  }

  @Test
  void nullListThrows() {
    assertThrows(IllegalArgumentException.class, () -> UserMapCard.toUserMap(null));
  }

  @Test
  void returnedMapIsUnmodifiable() {
    Map<UUID, UserMapCard.User> map =
        UserMapCard.toUserMap(List.of(new UserMapCard.User(UUID.randomUUID(), "foo@example.com")));
    assertThrows(
        UnsupportedOperationException.class,
        () -> map.put(UUID.randomUUID(), new UserMapCard.User(UUID.randomUUID(), "bar@example.com")));
  }
}
