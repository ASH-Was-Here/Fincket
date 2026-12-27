package com.fincket.app.util;

import java.math.*;
import java.util.*;

public final class Analytics {
  public static class Entry {
    public final String date, type, description;
    public final int category;
    public final BigDecimal amount;

    public Entry(String d, String t, int c, String s, BigDecimal a) {
      date = d;
      type = t;
      category = c;
      description = s;
      amount = a;
    }
  }

  public static class Month {
    public BigDecimal income = BigDecimal.ZERO, expense = BigDecimal.ZERO;
  }

  public static class Result {
    public final Map<String, Month> months = new LinkedHashMap<>();
    public final Map<Integer, BigDecimal> categories = new HashMap<>();
    public final List<Entry> unusual = new ArrayList<>();
    public final Set<String> recurring = new TreeSet<>();
    public BigDecimal forecast = BigDecimal.ZERO;
    public boolean historical;
  }

  public static Result analyze(
      List<Entry> entries, String today, int elapsed, int days, List<String> months) {
    Result r = new Result();
    for (String m : months) r.months.put(m, new Month());
    String current = today.substring(0, 7);
    Map<Integer, List<BigDecimal>> history = new HashMap<>();
    Map<String, Set<String>> repeats = new HashMap<>();
    List<Entry> active = new ArrayList<>();
    for (Entry e : entries) {
      if (e.date == null || e.amount == null || e.amount.signum() <= 0) continue;
      String d;
      try {
        d = DateKey.normalize(e.date);
      } catch (IllegalArgumentException ex) {
        continue;
      }
      if (d.compareTo(today) > 0) continue;
      String m = d.substring(0, 7);
      Month v = r.months.get(m);
      if (v == null) continue;
      if ("Income".equals(e.type)) {
        v.income = v.income.add(e.amount);
        continue;
      }
      if (!"Expense".equals(e.type)) continue;
      v.expense = v.expense.add(e.amount);
      if (m.equals(current)) {
        r.categories.merge(e.category, e.amount, BigDecimal::add);
        active.add(e);
      } else history.computeIfAbsent(e.category, k -> new ArrayList<>()).add(e.amount);
      if (e.description != null && !e.description.trim().isEmpty()) {
        String key =
            e.description.trim().toLowerCase(Locale.ROOT)
                + " | "
                + e.amount.stripTrailingZeros().toPlainString();
        repeats.computeIfAbsent(key, k -> new HashSet<>()).add(m);
      }
    }
    for (List<BigDecimal> h : history.values()) Collections.sort(h);
    for (Entry e : active) {
      List<BigDecimal> h = history.get(e.category);
      if (h == null || h.size() < 4) continue;
      BigDecimal q1 = h.get((h.size() - 1) / 4), q3 = h.get(3 * (h.size() - 1) / 4);
      if (e.amount.compareTo(q3.add(q3.subtract(q1).multiply(new BigDecimal("1.5")))) > 0)
        r.unusual.add(e);
    }
    for (Map.Entry<String, Set<String>> e : repeats.entrySet())
      if (e.getValue().size() >= 3) r.recurring.add(e.getKey());
    BigDecimal ema = null;
    for (Map.Entry<String, Month> e : r.months.entrySet()) {
      if (e.getKey().equals(current)) continue;
      if (e.getValue().expense.signum() == 0) continue;
      ema =
          ema == null
              ? e.getValue().expense
              : ema.add(e.getValue().expense).divide(BigDecimal.valueOf(2));
    }
    Month now = r.months.get(current);
    if (now != null) {
      BigDecimal pace =
          now.expense
              .multiply(BigDecimal.valueOf(days))
              .divide(BigDecimal.valueOf(Math.max(1, elapsed)), 2, RoundingMode.HALF_UP);
      r.historical = ema != null;
      r.forecast =
          (ema == null
                  ? pace
                  : pace.multiply(BigDecimal.valueOf(elapsed))
                      .add(ema.multiply(BigDecimal.valueOf(Math.max(0, days - elapsed))))
                      .divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP))
              .max(now.expense);
    }
    return r;
  }
}
