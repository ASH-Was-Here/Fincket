package com.fincket.app.data.repository;

import android.os.*;
import com.fincket.app.data.dao.FinancialGoalDao;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.*;
import com.fincket.app.util.GoalMath;
import java.util.concurrent.*;

public class FinancialGoalRepository {
  private static final ExecutorService EXEC = com.fincket.app.FincketApp.WRITES;
  private final AppDatabase db;
  public final FinancialGoalDao dao;

  public FinancialGoalRepository(AppDatabase db) {
    this.db = db;
    dao = db.goalDao();
  }

  public interface Result {
    void done(boolean ok);
  }

  private void run(Runnable r, Result cb) {
    EXEC.execute(
        () -> {
          boolean ok = true;
          try {
            db.runInTransaction(r);
          } catch (RuntimeException e) {
            ok = false;
            android.util.Log.e("Goals", "Operation failed");
          }
          final boolean result = ok;
          new Handler(Looper.getMainLooper()).post(() -> cb.done(result));
        });
  }

  public void save(FinancialGoal g, Result cb) {
    run(
        () -> {
          if (g.title.trim().isEmpty() || g.target <= 0 || g.target > 1000000000000000L)
            throw new IllegalArgumentException();
          if (g.id == 0) dao.insert(g);
          else if (dao.update(g) != 1) throw new IllegalStateException();
        },
        cb);
  }

  public void contribute(GoalContribution c, Result cb) {
    run(
        () -> {
          if (dao.find(c.goalId) == null || !GoalMath.valid(dao.saved(c.goalId), c.amount))
            throw new IllegalArgumentException();
          dao.contribute(c);
        },
        cb);
  }

  public void delete(FinancialGoal g, Result cb) {
    run(() -> dao.delete(g), cb);
  }
}
