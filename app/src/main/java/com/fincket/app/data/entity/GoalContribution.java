package com.fincket.app.data.entity;

import androidx.annotation.NonNull;
import androidx.room.*;

@Entity(
    tableName = "goal_contributions",
    foreignKeys =
        @ForeignKey(
            entity = FinancialGoal.class,
            parentColumns = "id",
            childColumns = "goalId",
            onDelete = ForeignKey.CASCADE),
    indices = @Index("goalId"))
public class GoalContribution {
  @PrimaryKey(autoGenerate = true)
  public long id;

  public long goalId, amount;
  @NonNull public String date = "";
}
