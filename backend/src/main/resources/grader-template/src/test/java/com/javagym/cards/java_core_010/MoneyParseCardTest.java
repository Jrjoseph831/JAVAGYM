package com.javagym.cards.java_core_010;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Currency;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MoneyParseCardTest {

  @Test
  void parsesValidMoney() {
    MoneyParseCard.Money money = MoneyParseCard.parseMoney("USD 12.34");
    assertEquals(Currency.getInstance("USD"), money.currency());
    assertEquals(new BigDecimal("12.34"), money.amount());
  }

  @Test
  void trimsAndUppercasesCurrency() {
    MoneyParseCard.Money money = MoneyParseCard.parseMoney("  usd 0 ");
    assertEquals(Currency.getInstance("USD"), money.currency());
    assertEquals(new BigDecimal("0"), money.amount());
  }

  @Test
  void rejectsNullOrBlank() {
    assertThrows(IllegalArgumentException.class, () -> MoneyParseCard.parseMoney(null));
    assertThrows(IllegalArgumentException.class, () -> MoneyParseCard.parseMoney("   "));
  }

  @Test
  void rejectsBadFormatOrCurrency() {
    assertThrows(IllegalArgumentException.class, () -> MoneyParseCard.parseMoney("USD"));
    assertThrows(IllegalArgumentException.class, () -> MoneyParseCard.parseMoney("US 1.00"));
    assertThrows(IllegalArgumentException.class, () -> MoneyParseCard.parseMoney("ZZZ 1.00"));
  }

  @Test
  void rejectsNegativeOrTooManyDecimals() {
    assertThrows(IllegalArgumentException.class, () -> MoneyParseCard.parseMoney("USD -0.01"));
    assertThrows(IllegalArgumentException.class, () -> MoneyParseCard.parseMoney("USD 1.234"));
  }
}

