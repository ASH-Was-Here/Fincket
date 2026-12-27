package com.fincket.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "transactions",
    indices = {@Index(value = {"date"}), @Index(value = {"type", "date"})})
public class Transaction {

  @PrimaryKey(autoGenerate = true)
  private int id;

  private long amountMinor;

  public long getAmountMinor() {
    return amountMinor;
  }

  public void setAmountMinor(long value) {
    amountMinor = value;
  }

  public Transaction() {}

  private String type;

  private String date;

  private int categoryId;

  private String description;

  @androidx.room.Ignore
  public Transaction(double amount, String type, String date, int categoryId, String description) {
    this.amountMinor = com.fincket.app.util.FinanceMath.minor(java.math.BigDecimal.valueOf(amount));
    this.type = type;
    this.date = date;
    this.categoryId = categoryId;
    this.description = description;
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

  public String getType() {
    return type;
  }

  public void setType(String type) {
    this.type = type;
  }

  public String getDate() {
    return date;
  }

  public void setDate(String date) {
    this.date = date;
  }

  public int getCategoryId() {
    return categoryId;
  }

  public void setCategoryId(int categoryId) {
    this.categoryId = categoryId;
  }

  public String getDescription() {
    return description;
  }

  public void setDescription(String description) {
    this.description = description;
  }
}
