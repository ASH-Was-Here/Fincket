package com.fincket.app.data.repository;

import android.content.Context;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.LiveData;
import com.fincket.app.R;
import com.fincket.app.data.dao.BudgetDao;
import com.fincket.app.data.entity.Budget;
import com.fincket.app.notification.SmartReminder;
import com.fincket.app.util.BudgetPeriod;
import com.fincket.app.util.BudgetPolicy;
import java.util.List;
import java.util.concurrent.ExecutorService;

public class BudgetRepository {
  private final BudgetDao budgetDao;
  private final Context app;
  private static final ExecutorService IO = com.fincket.app.FincketApp.WRITES;

  public BudgetRepository(Context context, BudgetDao dao) {
    app = context.getApplicationContext();
    budgetDao = dao;
  }

  public LiveData<List<Budget>> getAllBudgets() {
    return budgetDao.getAllBudgets();
  }

  public void getBudgetForMonth(int month, int year, BudgetCallback callback) {
    IO.execute(() -> callback.onResult(budgetDao.getBudgetForMonth(month, year)));
  }

  public void insert(Budget budget, SaveCallback callback) {
    save(budget, callback);
  }

  public void update(Budget budget, SaveCallback callback) {
    save(budget, callback);
  }

  private void save(Budget row, SaveCallback callback) {
    IO.execute(
        () -> {
          Context c = ContextCompat.getContextForLanguage(app);
          Budget collision;
          try {
            collision = budgetDao.save(row);
          } catch (RuntimeException e) {
            callback.onResult(false, c.getString(R.string.budget_write_failed));
            return;
          }
          if (collision != null) {
            BudgetPeriod p = BudgetPolicy.period(collision);
            String calendar =
                c.getString(p.persian ? R.string.budget_calendar_fa : R.string.budget_calendar_en);
            callback.onResult(false, c.getString(R.string.budget_collision, calendar, p.key()));
            return;
          }
          SmartReminder.checkNow(app);
          callback.onResult(true, c.getString(R.string.budget_saved));
        });
  }

  public void delete(Budget budget, DeleteCallback callback) {
    IO.execute(
        () -> {
          Context c = ContextCompat.getContextForLanguage(app);
          boolean ok;
          try {
            ok = budgetDao.delete(budget) == 1;
          } catch (RuntimeException e) {
            ok = false;
          }
          if (ok) SmartReminder.checkNow(app);
          callback.onResult(
              ok, c.getString(ok ? R.string.budget_deleted : R.string.budget_write_failed));
        });
  }

  public interface BudgetCallback {
    void onResult(Budget budget);
  }

  public interface SaveCallback {
    void onResult(boolean success, String message);
  }

  public interface DeleteCallback {
    void onResult(boolean success, String message);
  }
}
