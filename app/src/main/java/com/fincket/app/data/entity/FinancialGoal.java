package com.fincket.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.*;

@Entity(tableName = "financial_goals")
public class FinancialGoal {
  @PrimaryKey(autoGenerate = true)
  public long id;

  @ColumnInfo(defaultValue = "0")
  public int color;

  @NonNull public String title = "", dueDate = "";
  public long target;
  public int category, priority;
}
