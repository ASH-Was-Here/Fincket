package com.fincket.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Transaction;
import androidx.room.Update;
import com.fincket.app.data.entity.Budget;
import com.fincket.app.util.BudgetPolicy;
import java.util.List;

@Dao
public abstract class BudgetDao {
  @Insert
  protected abstract long insertRow(Budget budget);

  @Update
  protected abstract int updateRow(Budget budget);

  @Delete
  public abstract int delete(Budget budget);

  @Query("SELECT * FROM budgets ORDER BY year DESC, month DESC")
  public abstract LiveData<List<Budget>> getAllBudgets();

  @Query("SELECT * FROM budgets ORDER BY year, month, id")
  public abstract List<Budget> snapshot();

  @Query("SELECT * FROM budgets WHERE month = :month AND year = :year LIMIT 1")
  public abstract Budget getBudgetForMonth(int month, int year);

  /** Overlap check and write share the same Room transaction, even for concurrent callers. */
  @Transaction
  public Budget save(Budget candidate) {
    if (!Double.isFinite(candidate.getAmount()) || candidate.getAmount() <= 0)
      throw new IllegalArgumentException("Invalid budget limit");
    Budget conflict = BudgetPolicy.collision(candidate, snapshot());
    if (conflict != null) return conflict;
    if (candidate.getId() == 0) {
      if (insertRow(candidate) < 1) throw new IllegalStateException("Budget insert failed");
    } else if (updateRow(candidate) != 1) {
      throw new IllegalStateException("Budget no longer exists");
    }
    return null;
  }
}
