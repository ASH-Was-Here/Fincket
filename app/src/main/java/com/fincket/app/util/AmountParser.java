package com.fincket.app.util;

public final class AmountParser {
  private AmountParser() {}

  public static double parse(String input) {
    if (input == null || input.length() > 64) throw new NumberFormatException();
    StringBuilder normalized = new StringBuilder();
    for (char c : input.trim().toCharArray()) {
      if (c >= '\u06F0' && c <= '\u06F9') normalized.append((char) ('0' + c - '\u06F0'));
      else if (c >= '\u0660' && c <= '\u0669') normalized.append((char) ('0' + c - '\u0660'));
      else if (c == '\u066B') normalized.append('.');
      else normalized.append(c);
    }
    String value = normalized.toString().replace('\u066C', ',');
    if (!value.matches("(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)(?:\\.[0-9]+)?")) {
      throw new NumberFormatException("Invalid amount");
    }
    double result = Double.parseDouble(value.replace(",", ""));
    if (!Double.isFinite(result)) throw new NumberFormatException("Amount out of range");
    return result;
  }
}
