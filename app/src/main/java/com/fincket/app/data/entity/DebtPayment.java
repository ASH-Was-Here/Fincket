package com.fincket.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.*;

@Entity(
    tableName = "debt_payments",
    foreignKeys =
        @ForeignKey(
            entity = Debt.class,
            parentColumns = "id",
            childColumns = "debtId",
            onDelete = ForeignKey.CASCADE),
    indices = @Index("debtId"))
public class DebtPayment {
  @PrimaryKey(autoGenerate = true)
  public long id;

  public long debtId, amount;
  @NonNull public String date = "";
}
