package com.javagym.cards.java_core_011;

public final class RetryExecutorCard {

  @FunctionalInterface
  public interface CheckedSupplier<T> {
    T get() throws Exception;
  }

  public static <T> T retry(int attempts, CheckedSupplier<T> op) {
    if (attempts <= 0 || op == null) {
      throw new IllegalArgumentException("invalid inputs");
    }

    Exception last = null;
    for (int i = 0; i < attempts; i++) {
      try {
        return op.get();
      } catch (Exception e) {
        last = e;
      }
    }

    if (last instanceof RuntimeException runtime) {
      throw runtime;
    }
    throw new RuntimeException(last);
  }
}

