package com.fincket.app.util;

import android.content.Context;
import android.icu.util.Calendar;
import android.icu.util.ULocale;
import java.text.SimpleDateFormat;
import java.util.Locale;

/** One local civil month. Both calendar systems share the same [start,end) ISO date space. */
public final class BudgetPeriod {
  public final int year, month, day, days;
  public final String start, end;
  public final boolean persian;

  private BudgetPeriod(Calendar c, boolean persian) {
    this.persian = persian;
    year = c.get(Calendar.YEAR);
    month = c.get(Calendar.MONTH) + 1;
    day = c.get(Calendar.DAY_OF_MONTH);
    days = c.getActualMaximum(Calendar.DAY_OF_MONTH);
    Calendar first = (Calendar) c.clone();
    first.set(Calendar.DAY_OF_MONTH, 1);
    first.set(Calendar.HOUR_OF_DAY, 12);
    SimpleDateFormat iso = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    iso.setTimeZone(java.util.TimeZone.getTimeZone(c.getTimeZone().getID()));
    start = iso.format(first.getTime());
    first.add(Calendar.MONTH, 1);
    end = iso.format(first.getTime());
  }

  private static Calendar calendar(boolean persian) {
    return Calendar.getInstance(
        new ULocale(persian ? "fa_IR@calendar=persian" : "en_US@calendar=gregorian"));
  }

  // Schema v10 stores a year/month pair. Same convention as the original editor.
  public static boolean isPersianYear(int year) {
    return year < 1700;
  }

  public static BudgetPeriod of(int year, int month) {
    if (month < 1 || month > 12 || year < 1 || year >= 9999)
      throw new IllegalArgumentException("Invalid budget month");
    boolean persian = isPersianYear(year);
    Calendar c = calendar(persian);
    c.clear();
    c.set(year, month - 1, 1, 12, 0, 0);
    return new BudgetPeriod(c, persian);
  }

  public static boolean persian(Context c) {
    return c.getSharedPreferences("budget_calendar", 0).getBoolean("persian", false);
  }

  public static void select(Context c, boolean value) {
    c.getSharedPreferences("budget_calendar", 0).edit().putBoolean("persian", value).apply();
  }

  public static BudgetPeriod at(boolean persian, long instant) {
    Calendar c = calendar(persian);
    c.setTimeInMillis(instant);
    return new BudgetPeriod(c, persian);
  }

  public static BudgetPeriod current(boolean persian) {
    return at(persian, System.currentTimeMillis());
  }

  public boolean contains(String date) {
    return date != null && date.compareTo(start) >= 0 && date.compareTo(end) < 0;
  }

  public boolean overlaps(BudgetPeriod other) {
    return start.compareTo(other.end) < 0 && other.start.compareTo(end) < 0;
  }

  public String key() {
    return String.format(Locale.US, "%04d-%02d", year, month);
  }

  public static long nextReminder(Context c) {
    Calendar cal = calendar(persian(c));
    cal.set(Calendar.DAY_OF_MONTH, 1);
    cal.add(Calendar.MONTH, 1);
    cal.set(Calendar.HOUR_OF_DAY, 9);
    cal.set(Calendar.MINUTE, 0);
    cal.set(Calendar.SECOND, 0);
    cal.set(Calendar.MILLISECOND, 0);
    return cal.getTimeInMillis();
  }
}
