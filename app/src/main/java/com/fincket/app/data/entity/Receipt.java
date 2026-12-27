package com.fincket.app.data.entity;

import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

@Entity(
    tableName = "receipts",
    indices = {
      @Index(
          value = {"imageHash"},
          unique = true),
      @Index(value = {"date"}),
      @Index(value = {"shop"})
    })
public class Receipt {
  @PrimaryKey(autoGenerate = true)
  private int id;

  private String imagePath;
  private String imageHash;
  private String shop;
  private String amount;
  private String currency;
  private String date;
  private String rawText;
  private String suggestedCategory;
  private long createdAt;
  private int transactionId;

  public Receipt(
      String imagePath,
      String imageHash,
      String shop,
      String amount,
      String currency,
      String date,
      String rawText,
      String suggestedCategory,
      long createdAt,
      int transactionId) {
    this.imagePath = imagePath;
    this.imageHash = imageHash;
    this.shop = shop;
    this.amount = amount;
    this.currency = currency;
    this.date = date;
    this.rawText = rawText;
    this.suggestedCategory = suggestedCategory;
    this.createdAt = createdAt;
    this.transactionId = transactionId;
  }

  public int getId() {
    return id;
  }

  public void setId(int v) {
    id = v;
  }

  public String getImagePath() {
    return imagePath;
  }

  public String getImageHash() {
    return imageHash;
  }

  public String getShop() {
    return shop;
  }

  public String getAmount() {
    return amount;
  }

  public String getCurrency() {
    return currency;
  }

  public String getDate() {
    return date;
  }

  public String getRawText() {
    return rawText;
  }

  public String getSuggestedCategory() {
    return suggestedCategory;
  }

  public long getCreatedAt() {
    return createdAt;
  }

  public int getTransactionId() {
    return transactionId;
  }

  public void setShop(String v) {
    shop = v;
  }

  public void setAmount(String v) {
    amount = v;
  }

  public void setDate(String v) {
    date = v;
  }

  public void setCurrency(String v) {
    currency = v;
  }

  public void setRawText(String v) {
    rawText = v;
  }

  public void setSuggestedCategory(String v) {
    suggestedCategory = v;
  }

  public void setTransactionId(int v) {
    transactionId = v;
  }
}
