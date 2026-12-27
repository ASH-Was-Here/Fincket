package com.fincket.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.*;

@Entity(tableName = "debts")
public class Debt {
  @PrimaryKey(autoGenerate = true)
  public long id;

  @NonNull public String title = "", party = "", kind = "DEBT", dueDate = "", note = "";
  public long total, installment;
  public int installments;
  public double annualRate;
}
