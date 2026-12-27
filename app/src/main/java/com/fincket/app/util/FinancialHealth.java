package com.fincket.app.util;

public final class FinancialHealth {
  private static double clamp(double x) {
    return Math.max(0, Math.min(1, x));
  }

  public static int score(
      double income, double expense, double budget, boolean overdue, double previous) {
    return score(income, expense, budget, expense, overdue, previous);
  }

  public static int score(
      double income,
      double expense,
      double budget,
      double budgetExpense,
      boolean overdue,
      double previous) {
    if (!(income > 0) || !Double.isFinite(income) || !Double.isFinite(expense)) return -1;
    double points = 30 * clamp((income - expense) / income / .2) + (overdue ? 0 : 20), weight = 50;
    if (budget > 0 && Double.isFinite(budget)) {
      points += 25 * clamp(2 - budgetExpense / budget);
      weight += 25;
    }
    if (previous > 0 && Double.isFinite(previous)) {
      points += 10 * clamp(2 - expense / previous);
      weight += 10;
    }
    return (int) Math.round(100 * points / weight);
  }
}
