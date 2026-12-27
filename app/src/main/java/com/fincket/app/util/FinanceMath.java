package com.fincket.app.util;

import java.math.BigDecimal;

public final class FinanceMath {
  private FinanceMath() {}

  /** Convert a positive IRT amount exactly once at the storage boundary. */
  public static long minor(BigDecimal amount) {
    BigDecimal rounded = amount.setScale(2, java.math.RoundingMode.HALF_UP);
    if (rounded.signum() <= 0 || rounded.compareTo(BigDecimal.valueOf(10_000_000_000_000L)) > 0)
      throw new NumberFormatException("Amount outside permitted range");
    return rounded.movePointRight(2).longValueExact();
  }

  public static BigDecimal total(java.util.List<Long> amounts) {
    BigDecimal sum = BigDecimal.ZERO;
    for (Long n : amounts) if (n != null) sum = sum.add(BigDecimal.valueOf(n, 2));
    return sum;
  }

  public static double sumMinor(java.util.List<Long> amounts) {
    return total(amounts).doubleValue();
  }

  public static int threshold(BigDecimal spent, BigDecimal limit) {
    if (limit.signum() <= 0) return 0;
    if (spent.compareTo(limit) >= 0) return 100;
    return spent.multiply(BigDecimal.valueOf(5)).compareTo(limit.multiply(BigDecimal.valueOf(4)))
            >= 0
        ? 80
        : 0;
  }

  public static BigDecimal decimal(double amount) {
    return BigDecimal.valueOf(amount);
  }

  public static double sum(java.util.List<Double> amounts) {
    BigDecimal total = BigDecimal.ZERO;
    for (Double amount : amounts) if (amount != null) total = total.add(decimal(amount));
    return total.doubleValue();
  }

  public static double subtract(double a, double b) {
    return decimal(a).subtract(decimal(b)).doubleValue();
  }
}
