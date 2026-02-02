package com.javagym.cards.java_core_010;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Locale;

public final class MoneyParseCard {

  public record Money(Currency currency, BigDecimal amount) {}

  public static Money parseMoney(String input) {
    if (input == null || input.isBlank()) {
      throw new IllegalArgumentException("input must not be blank");
    }

    String trimmed = input.trim();
    String[] parts = trimmed.split("\\s+");
    if (parts.length != 2) {
      throw new IllegalArgumentException("invalid format");
    }

    Currency currency;
    try {
      currency = Currency.getInstance(parts[0].toUpperCase(Locale.ROOT));
    } catch (IllegalArgumentException e) {
      throw new IllegalArgumentException("invalid currency", e);
    }

    BigDecimal amount;
    try {
      amount = new BigDecimal(parts[1]);
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("invalid amount", e);
    }

    if (amount.scale() > 2) {
      throw new IllegalArgumentException("amount has too many decimals");
    }
    if (amount.compareTo(BigDecimal.ZERO) < 0) {
      throw new IllegalArgumentException("amount must be >= 0");
    }

    return new Money(currency, amount);
  }
}

