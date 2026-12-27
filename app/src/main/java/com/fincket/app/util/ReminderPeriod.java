package com.fincket.app.util;

import java.text.*;
import java.util.*;

/** Calendar-day recurrence, independent of language and daylight saving. */
public final class ReminderPeriod {
  private ReminderPeriod() {}

  private static Calendar parse(String s) {
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    f.setTimeZone(TimeZone.getTimeZone("UTC"));
    f.setLenient(false);
    Calendar c = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
    try {
      c.setTime(f.parse(DateKey.normalize(s)));
      return c;
    } catch (ParseException e) {
      throw new IllegalArgumentException(e);
    }
  }

  public static String occurrence(String anchor, String today, int period) {
    Calendar a = parse(anchor), t = parse(today);
    if (t.before(a) || period < 1 || period > 3) return null;
    long days = (t.getTimeInMillis() - a.getTimeInMillis()) / 86400000L;
    if (period == 1 || period == 2) {
      int step = period == 1 ? 1 : 7;
      a.add(Calendar.DATE, (int) (days / step * step));
    } else {
      int day = a.get(Calendar.DAY_OF_MONTH);
      int months =
          (t.get(Calendar.YEAR) - a.get(Calendar.YEAR)) * 12
              + t.get(Calendar.MONTH)
              - a.get(Calendar.MONTH);
      a.set(Calendar.DAY_OF_MONTH, 1);
      a.add(Calendar.MONTH, months);
      a.set(Calendar.DAY_OF_MONTH, Math.min(day, a.getActualMaximum(Calendar.DAY_OF_MONTH)));
      if (a.after(t)) {
        a.set(Calendar.DAY_OF_MONTH, 1);
        a.add(Calendar.MONTH, -1);
        a.set(Calendar.DAY_OF_MONTH, Math.min(day, a.getActualMaximum(Calendar.DAY_OF_MONTH)));
      }
    }
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    f.setTimeZone(TimeZone.getTimeZone("UTC"));
    return f.format(a.getTime());
  }
}
