package com.javagym.cards.java_core_011;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RetryExecutorCardTest {

  @Test
  void throwsOnInvalidInputs() {
    assertThrows(IllegalArgumentException.class, () -> RetryExecutorCard.retry(0, () -> 1));
    assertThrows(IllegalArgumentException.class, () -> RetryExecutorCard.retry(1, null));
  }

  @Test
  void returnsOnFirstSuccess() {
    assertEquals("ok", RetryExecutorCard.retry(3, () -> "ok"));
  }

  @Test
  void retriesUntilSuccess() {
    AtomicInteger calls = new AtomicInteger();
    String out = RetryExecutorCard.retry(5, () -> {
      if (calls.getAndIncrement() < 2) {
        throw new IOException("no");
      }
      return "yes";
    });
    assertEquals("yes", out);
    assertEquals(3, calls.get());
  }

  @Test
  void wrapsCheckedExceptionWhenAllAttemptsFail() {
    RuntimeException ex = assertThrows(RuntimeException.class, () -> RetryExecutorCard.retry(2, () -> {
      throw new IOException("nope");
    }));
    assertEquals(IOException.class, ex.getCause().getClass());
  }

  @Test
  void rethrowsRuntimeExceptionWhenAllAttemptsFail() {
    IllegalStateException ex = assertThrows(IllegalStateException.class, () -> RetryExecutorCard.retry(2, () -> {
      throw new IllegalStateException("boom");
    }));
    assertEquals("boom", ex.getMessage());
  }
}

