package com.fincket.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.*;
import com.fincket.app.data.entity.*;
import java.util.List;

@Dao
public interface FinancialGoalDao {
  @Query("SELECT * FROM financial_goals ORDER BY priority DESC,id")
  LiveData<List<FinancialGoal>> goals();

  @Query("SELECT * FROM goal_contributions ORDER BY date DESC,id DESC")
  LiveData<List<GoalContribution>> contributions();

  @Query(
      "SELECT * FROM financial_goals WHERE dueDate != '' AND target > (SELECT"
          + " COALESCE(SUM(amount),0) FROM goal_contributions WHERE goalId=financial_goals.id)")
  List<FinancialGoal> activeForReminders();

  @Query(
      "SELECT * FROM financial_goals WHERE target > (SELECT COALESCE(SUM(amount),0) FROM"
          + " goal_contributions WHERE goalId=financial_goals.id)")
  List<FinancialGoal> activeForSaving();

  @Query("SELECT * FROM financial_goals WHERE id=:id")
  FinancialGoal find(long id);

  @Query("SELECT COALESCE(SUM(amount),0) FROM goal_contributions WHERE goalId=:id")
  long saved(long id);

  @Insert
  long insert(FinancialGoal g);

  @Update
  int update(FinancialGoal g);

  @Delete
  int delete(FinancialGoal g);

  @Insert
  long contribute(GoalContribution c);
}
