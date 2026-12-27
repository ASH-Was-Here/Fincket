package com.fincket.app.util;

public final class GoalMath {
  private GoalMath() {}

  public static long remaining(long target, long saved) {
    return Math.max(0, target - saved);
  }

  public static int percent(long target, long saved) {
    return target <= 0 ? 0 : (int) Math.min(100, saved * 100 / target);
  }

  public static boolean valid(long saved, long amount) {
    return saved >= 0 && amount != 0 && amount >= -saved && amount <= 1000000000000000L - saved;
  }

  public static long ceil(long amount, long days) {
    if (days <= 0 || amount < 0) throw new IllegalArgumentException();
    return amount / days + (amount % days == 0 ? 0 : 1);
  }
}
