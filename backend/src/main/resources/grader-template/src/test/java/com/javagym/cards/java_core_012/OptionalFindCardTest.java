package com.javagym.cards.java_core_012;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class OptionalFindCardTest {

  @Test
  void throwsOnInvalidInputs() {
    assertThrows(IllegalArgumentException.class, () -> OptionalFindCard.findByEmail(null, "a@b.com"));
    assertThrows(IllegalArgumentException.class, () -> OptionalFindCard.findByEmail(List.of(), null));
    assertThrows(IllegalArgumentException.class, () -> OptionalFindCard.findByEmail(List.of(), " "));
  }

  @Test
  void returnsFirstMatchingUser() {
    UUID id = UUID.randomUUID();
    OptionalFindCard.User u1 = new OptionalFindCard.User(id, "a@b.com");
    OptionalFindCard.User u2 = new OptionalFindCard.User(UUID.randomUUID(), "a@b.com");
    Optional<OptionalFindCard.User> found = OptionalFindCard.findByEmail(List.of(u1, u2), "a@b.com");
    assertTrue(found.isPresent());
    assertEquals(id, found.get().id());
  }

  @Test
  void trimsAndLowercasesEmailForComparison() {
    OptionalFindCard.User u1 = new OptionalFindCard.User(UUID.randomUUID(), "  A@B.com ");
    Optional<OptionalFindCard.User> found = OptionalFindCard.findByEmail(List.of(u1), " a@b.com ");
    assertTrue(found.isPresent());
  }

  @Test
  void ignoresNullUsersOrNullEmails() {
    OptionalFindCard.User u1 = new OptionalFindCard.User(UUID.randomUUID(), null);
    List<OptionalFindCard.User> users = new ArrayList<>();
    users.add(null);
    users.add(u1);
    Optional<OptionalFindCard.User> found = OptionalFindCard.findByEmail(users, "a@b.com");
    assertFalse(found.isPresent());
  }

  @Test
  void returnsEmptyWhenNotFound() {
    OptionalFindCard.User u1 = new OptionalFindCard.User(UUID.randomUUID(), "x@y.com");
    Optional<OptionalFindCard.User> found = OptionalFindCard.findByEmail(List.of(u1), "a@b.com");
    assertFalse(found.isPresent());
  }
}
