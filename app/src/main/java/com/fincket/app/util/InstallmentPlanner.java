package com.fincket.app.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Read-only repayment projection. It never writes payments to the database. */
public final class InstallmentPlanner {
  private InstallmentPlanner() {}

  public static final class Row {
    public final int number;
    public final String date;
    public final long openingBalance, interest, payment, principal, closingBalance;

    Row(
        int number,
        String date,
        long opening,
        long interest,
        long payment,
        long principal,
        long closing) {
      this.number = number;
      this.date = date;
      this.openingBalance = opening;
      this.interest = interest;
      this.payment = payment;
      this.principal = principal;
      this.closingBalance = closing;
    }
  }

  public static final class Result {
    public final List<Row> rows;
    public final boolean insufficientPayment;
    public final long totalInterest;

    Result(List<Row> rows, boolean insufficient, long interest) {
      this.rows = rows;
      this.insufficientPayment = insufficient;
      this.totalInterest = interest;
    }
  }

  /** annualRate is percent (e.g. 18 means 18%); all money values are the app's minor units. */
  public static Result build(
      long balance,
      long fixedPayment,
      int maxInstallments,
      double annualRate,
      String firstDueDate) {
    if (balance < 0
        || fixedPayment < 0
        || maxInstallments < 0
        || maxInstallments > 1200
        || !Double.isFinite(annualRate)
        || annualRate < 0
        || annualRate > 1000) throw new IllegalArgumentException("Invalid schedule inputs");
    if (balance == 0) return new Result(new ArrayList<Row>(), false, 0);
    if (maxInstallments == 0) maxInstallments = 1200;
    Calendar first = Calendar.getInstance(TimeZone.getTimeZone("UTC"), Locale.US);
    first.setLenient(false);
    SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
    parser.setTimeZone(TimeZone.getTimeZone("UTC"));
    parser.setLenient(false);
    try {
      first.setTime(parser.parse(DateKey.normalize(firstDueDate)));
    } catch (java.text.ParseException ex) {
      throw new IllegalArgumentException("Invalid first due date", ex);
    }
    BigDecimal monthlyRate =
        BigDecimal.valueOf(annualRate).divide(BigDecimal.valueOf(1200), 12, RoundingMode.HALF_UP);
    long payment = fixedPayment;
    if (payment == 0) {
      if (annualRate == 0) payment = divideCeiling(balance, maxInstallments);
      else {
        double r = monthlyRate.doubleValue();
        double factor = r / (1.0 - Math.pow(1.0 + r, -maxInstallments));
        payment =
            BigDecimal.valueOf(balance)
                .multiply(BigDecimal.valueOf(factor))
                .setScale(0, RoundingMode.CEILING)
                .longValueExact();
      }
    }
    List<Row> rows = new ArrayList<>();
    long remaining = balance, interestTotal = 0;
    boolean insufficient = false;
    for (int i = 1; i <= maxInstallments && remaining > 0; i++) {
      long interest =
          BigDecimal.valueOf(remaining)
              .multiply(monthlyRate)
              .setScale(0, RoundingMode.HALF_UP)
              .longValueExact();
      if (payment <= interest) {
        insufficient = true;
        break;
      }
      long due = Math.min(Math.addExact(remaining, interest), payment);
      long principal = due - interest;
      long closing = remaining - principal;
      Calendar dueDate = (Calendar) first.clone();
      int originalDay = first.get(Calendar.DAY_OF_MONTH);
      dueDate.set(Calendar.DAY_OF_MONTH, 1);
      dueDate.add(Calendar.MONTH, i - 1);
      int maxDay = dueDate.getActualMaximum(Calendar.DAY_OF_MONTH);
      dueDate.set(Calendar.DAY_OF_MONTH, Math.min(originalDay, maxDay));
      rows.add(
          new Row(
              i, parser.format(dueDate.getTime()), remaining, interest, due, principal, closing));
      interestTotal = Math.addExact(interestTotal, interest);
      remaining = closing;
    }
    if (remaining > 0 && rows.size() == maxInstallments) insufficient = true;
    return new Result(rows, insufficient, interestTotal);
  }

  private static long divideCeiling(long value, int divisor) {
    return BigDecimal.valueOf(value)
        .divide(BigDecimal.valueOf(divisor), 0, RoundingMode.CEILING)
        .longValueExact();
  }
}
