package com.fincket.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "budgets",
    indices = {
      @Index(
          value = {"month", "year"},
          unique = true)
    })
public class Budget {

  @PrimaryKey(autoGenerate = true)
  private int id;

  private long amountMinor;

  public long getAmountMinor() {
    return amountMinor;
  }

  public void setAmountMinor(long value) {
    amountMinor = value;
  }

  public Budget() {}

  private int month;

  private int year;

  @androidx.room.Ignore
  public Budget(double amount, int month, int year) {

    this.amountMinor = com.fincket.app.util.FinanceMath.minor(java.math.BigDecimal.valueOf(amount));

    this.month = month;

    this.year = year;
  }

  public int getId() {

    return id;
  }

  public void setId(int id) {

    this.id = id;
  }

  public double getAmount() {

    return java.math.BigDecimal.valueOf(amountMinor, 2).doubleValue();
  }

  public void setAmount(double amount) {

    this.amountMinor = com.fincket.app.util.FinanceMath.minor(java.math.BigDecimal.valueOf(amount));
  }

  public int getMonth() {

    return month;
  }

  public void setMonth(int month) {

    this.month = month;
  }

  public int getYear() {

    return year;
  }

  public void setYear(int year) {

    this.year = year;
  }
}
