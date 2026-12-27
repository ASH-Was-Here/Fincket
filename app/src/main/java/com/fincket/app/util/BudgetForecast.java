package com.fincket.app.util;

public final class BudgetForecast {
  private BudgetForecast() {}

  public static double projected(double spent, int day, int days) {
    if (!Double.isFinite(spent) || spent < 0 || day < 1 || days < day)
      throw new IllegalArgumentException();
    return spent / day * days;
  }

  public static int progress(double spent, double budget) {
    if (!Double.isFinite(spent) || !Double.isFinite(budget) || budget <= 0) return 0;
    return (int) Math.round(Math.max(0, Math.min(100, spent / budget * 100)));
  }
}
