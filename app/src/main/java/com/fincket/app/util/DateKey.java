package com.fincket.app.util;

import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Locale;

public final class DateKey {
  private DateKey() {}

  public static String normalize(String input) {
    if (input == null) throw new IllegalArgumentException("Invalid date");
    StringBuilder out = new StringBuilder();
    for (char c : input.trim().toCharArray()) {
      int d = Character.digit(c, 10);
      out.append(d >= 0 ? (char) ('0' + d) : c);
    }
    String value = out.toString();
    if (!value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}"))
      throw new IllegalArgumentException("Invalid date");
    SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    f.setLenient(false);
    ParsePosition pos = new ParsePosition(0);
    if (f.parse(value, pos) == null || pos.getIndex() != value.length())
      throw new IllegalArgumentException("Invalid date");
    return value;
  }
}
