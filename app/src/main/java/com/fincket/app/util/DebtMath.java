package com.fincket.app.util;

import java.math.BigDecimal;

public final class DebtMath {
  private DebtMath() {}

  // Exact hundredths of one toman.
  public static long parse(String s) {
    StringBuilder b = new StringBuilder();
    for (char c : s.trim().toCharArray()) {
      int d = Character.digit(c, 10);
      b.append(d >= 0 ? (char) ('0' + d) : c == '\u066B' ? '.' : c == '\u066C' ? ',' : c);
    }
    String v = b.toString();
    if (!v.matches("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]{1,2})?"))
      throw new IllegalArgumentException();
    long n = new BigDecimal(v.replace(",", "")).movePointRight(2).longValueExact();
    if (n <= 0 || n > 1000000000000000L) throw new IllegalArgumentException();
    return n;
  }

  public static long remaining(long total, long paid) {
    return Math.max(0, total - paid);
  }

  public static int percent(long total, long paid) {
    return total <= 0 ? 0 : (int) Math.min(100, paid * 100 / total);
  }

  public static boolean canPay(long total, long paid, long amount) {
    return amount > 0 && amount <= remaining(total, paid);
  }

  public static String plain(long n) {
    return BigDecimal.valueOf(n, 2).stripTrailingZeros().toPlainString();
  }
}
