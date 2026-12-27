package com.fincket.app.util;

import java.math.*;
import java.util.*;

/** Read-only monthly simulation in integer hundredths. */
public final class Settlement {
  public static final class Item {
    public final String name;
    public final long balance, minimum;
    public final BigDecimal rate;

    public Item(String name, long balance, long minimum, BigDecimal rate) {
      if (balance < 0 || minimum < 0 || rate.signum() < 0) throw new IllegalArgumentException();
      this.name = name;
      this.balance = balance;
      this.minimum = minimum;
      this.rate = rate;
    }
  }

  public static final class Result {
    public BigDecimal interest = BigDecimal.ZERO;
    public final List<BigDecimal> balances = new ArrayList<>();
    public final List<String> order = new ArrayList<>();
    public final List<BigDecimal> firstPayments = new ArrayList<>();
    public int firstPriority = -1;
    public boolean complete, shortfall;
    public int months;
  }

  public static Result run(List<Item> items, long budget, boolean avalanche, boolean accrue) {
    return run(items, budget, avalanche, accrue, 600);
  }

  public static Result run(
      List<Item> items, long budget, boolean avalanche, boolean accrue, int maxMonths) {
    if (maxMonths < 1 || maxMonths > 600) throw new IllegalArgumentException();
    if (budget <= 0) throw new IllegalArgumentException();
    Result r = new Result();
    int n = items.size();
    BigDecimal[] b = new BigDecimal[n];
    for (int i = 0; i < n; i++) b[i] = BigDecimal.valueOf(items.get(i).balance);
    r.balances.add(sum(b));
    for (int month = 1; month <= maxMonths && sum(b).signum() > 0; month++) {
      BigDecimal[] next = b.clone();
      BigDecimal interest = BigDecimal.ZERO, required = BigDecimal.ZERO;
      for (int i = 0; i < n; i++) {
        BigDecimal fee =
            accrue
                ? b[i].multiply(items.get(i).rate)
                    .divide(BigDecimal.valueOf(1200), 0, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;
        next[i] = b[i].add(fee);
        interest = interest.add(fee);
        required = required.add(next[i].min(BigDecimal.valueOf(items.get(i).minimum)));
      }
      BigDecimal cash = BigDecimal.valueOf(budget);
      if (required.compareTo(cash) > 0) {
        r.shortfall = true;
        break;
      }
      for (int i = 0; i < n; i++) {
        BigDecimal p = next[i].min(BigDecimal.valueOf(items.get(i).minimum));
        next[i] = next[i].subtract(p);
        cash = cash.subtract(p);
      }
      List<Integer> order = new ArrayList<>();
      for (int i = 0; i < n; i++) order.add(i);
      order.sort(
          (i, j) -> {
            int c =
                avalanche
                    ? items.get(j).rate.compareTo(items.get(i).rate)
                    : next[i].compareTo(next[j]);
            return c != 0 ? c : Integer.compare(i, j);
          });
      for (int i : order) {
        if (month == 1 && r.firstPriority < 0 && cash.signum() > 0 && next[i].signum() > 0)
          r.firstPriority = i;
        BigDecimal p = next[i].min(cash);
        next[i] = next[i].subtract(p);
        cash = cash.subtract(p);
      }
      if (month == 1)
        for (int i = 0; i < n; i++) {
          BigDecimal fee =
              accrue
                  ? b[i].multiply(items.get(i).rate)
                      .divide(BigDecimal.valueOf(1200), 0, RoundingMode.HALF_UP)
                  : BigDecimal.ZERO;
          r.firstPayments.add(b[i].add(fee).subtract(next[i]));
        }
      for (int i = 0; i < n; i++)
        if (b[i].signum() > 0 && next[i].signum() == 0) r.order.add(items.get(i).name);
      b = next;
      r.interest = r.interest.add(interest);
      r.months = month;
      r.balances.add(sum(b));
    }
    r.complete = sum(b).signum() == 0;
    return r;
  }

  private static BigDecimal sum(BigDecimal[] a) {
    BigDecimal s = BigDecimal.ZERO;
    for (BigDecimal b : a) s = s.add(b);
    return s;
  }
}
