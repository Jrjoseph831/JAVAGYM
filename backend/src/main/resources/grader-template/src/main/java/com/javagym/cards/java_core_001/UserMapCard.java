package com.javagym.cards.java_core_001;

import java.util.*;

public final class UserMapCard {
  public static Map<UUID, User> toUserMap(List<User> users) {
    if (users == null) {
      throw new IllegalArgumentException("users must not be null");
    }

    Map<UUID, User> map = new LinkedHashMap<>();
    for (User user : users) {
      map.put(user.id(), user);
    }

    return Collections.unmodifiableMap(map);
  }

  public record User(UUID id, String email) {}
}
