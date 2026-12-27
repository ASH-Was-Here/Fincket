package com.fincket.app.util;

import android.widget.EditText;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** A form captures one exchange rate; unchanged values retain their exact base amount. */
public final class CurrencyInput {
  private BigDecimal rate;
  private final CharSequence baseHint;
  private final EditText field;
  private BigDecimal original;
  private String initial;

  public CurrencyInput(EditText field) {
    this.field = field;
    baseHint = field.getHint();
    rate =
        ExchangeRate.wantsUsd(field.getContext()) ? ExchangeRate.cached(field.getContext()) : null;
    field.setHint(field.getHint() == null ? unit() : field.getHint() + " (" + unit() + ")");
  }

  public void saveState(android.os.Bundle state) {
    state.putString("amount.rate", rate == null ? "" : rate.toPlainString());
    state.putString("amount.original", original == null ? null : original.toPlainString());
    state.putString("amount.initial", initial);
  }

  public void restoreState(android.os.Bundle state) {
    if (state == null || !state.containsKey("amount.rate")) return;
    String value = state.getString("amount.rate", "");
    rate = value.isEmpty() ? null : new BigDecimal(value);
    String old = state.getString("amount.original");
    original = old == null ? null : new BigDecimal(old);
    initial = state.getString("amount.initial");
    field.setHint(baseHint == null ? unit() : baseHint + " (" + unit() + ")");
  }

  public void clear() {
    original = null;
    initial = null;
    field.setText("");
    field.setError(null);
  }

  public String unit() {
    return rate == null ? "IRT" : "USD";
  }

  public void setBase(BigDecimal amount) {
    original = amount;
    initial =
        (rate == null
                ? amount
                : amount.multiply(BigDecimal.TEN).divide(rate, 2, RoundingMode.HALF_UP))
            .stripTrailingZeros()
            .toPlainString();
    field.setText(initial);
  }

  public BigDecimal base() {
    String text = field.getText().toString().trim();
    if (original != null && text.equals(initial)) return original;
    double validated = AmountParser.parse(text);
    if (validated <= 0) throw new NumberFormatException("Invalid amount");
    StringBuilder n = new StringBuilder();
    for (char c : text.toCharArray()) {
      int d = Character.digit(c, 10);
      if (d >= 0) n.append(d);
      else if (c == '.' || c == '\u066B') n.append('.');
    }
    BigDecimal value = new BigDecimal(n.toString());
    return rate == null
        ? value
        : value.multiply(rate).divide(BigDecimal.TEN, 2, RoundingMode.HALF_UP);
  }

  public double amount() {
    double v = BigDecimal.valueOf(minor(), 2).doubleValue();
    if (!Double.isFinite(v) || v <= 0) throw new NumberFormatException("Invalid amount");
    return v;
  }

  public long minor() {
    return FinanceMath.minor(base());
  }
}
