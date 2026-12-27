package com.fincket.app.util;

import java.math.*;
import java.text.*;
import java.util.*;

/** Read-only suggestions; never creates payments. */
public final class ReminderAdvice {
  private ReminderAdvice() {}

  public static Settlement.Result plan(
      List<Settlement.Item> items, long budget, int method, boolean interest) {
    if (method != 1 && method != 2) return null;
    return Settlement.run(items, budget, method == 2, interest, 1);
  }

  public static long saving(long remaining, String today, String deadline, int period) {
    if (remaining <= 0 || deadline == null || deadline.isEmpty() || period < 1 || period > 3)
      return 0;
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    f.setTimeZone(TimeZone.getTimeZone("UTC"));
    f.setLenient(false);
    try {
      long days =
          (f.parse(DateKey.normalize(deadline)).getTime()
                  - f.parse(DateKey.normalize(today)).getTime())
              / 86400000L;
      if (days <= 0) return 0;
      long span = period == 1 ? 1 : period == 2 ? 7 : 30;
      return BigDecimal.valueOf(remaining)
          .multiply(BigDecimal.valueOf(Math.min(span, days)))
          .divide(BigDecimal.valueOf(days), 0, RoundingMode.CEILING)
          .longValueExact();
    } catch (ParseException | IllegalArgumentException e) {
      return 0;
    }
  }
}
