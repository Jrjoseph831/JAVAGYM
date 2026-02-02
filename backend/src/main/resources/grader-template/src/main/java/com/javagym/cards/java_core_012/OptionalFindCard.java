package com.javagym.cards.java_core_012;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class OptionalFindCard {

  public record User(UUID id, String email) {}

  public static Optional<User> findByEmail(List<User> users, String email) {
    if (users == null || email == null || email.isBlank()) {
      throw new IllegalArgumentException("invalid inputs");
    }

    String needle = email.trim().toLowerCase(Locale.ROOT);
    return users.stream()
        .filter(Objects::nonNull)
        .filter(user -> user.email() != null)
        .filter(user -> user.email().trim().toLowerCase(Locale.ROOT).equals(needle))
        .findFirst();
  }
}

