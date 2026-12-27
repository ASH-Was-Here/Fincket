package com.fincket.app.data.repository;

import android.content.Context;
import androidx.lifecycle.LiveData;
import com.fincket.app.data.dao.TransactionDao;
import com.fincket.app.data.entity.Transaction;
import com.fincket.app.notification.SmartReminder;
import java.util.List;
import java.util.concurrent.ExecutorService;

public class TransactionRepository {

  private final TransactionDao transactionDao;
  private final Context appContext;

  private static final ExecutorService executorService = com.fincket.app.FincketApp.WRITES;

  public TransactionRepository(Context context, TransactionDao transactionDao) {
    this.appContext = context.getApplicationContext();
    this.transactionDao = transactionDao;
  }

  private void refreshBudgetNotifications() {
    // Runs on the repository executor after Room has committed the mutation.
    SmartReminder.checkNow(appContext);
  }

  public LiveData<List<Transaction>> getAllTransactions() {
    return transactionDao.getAllTransactions();
  }

  public void getTransactionById(int id, TransactionCallback callback) {

    executorService.execute(
        () -> {
          Transaction transaction;
          try {
            transaction = transactionDao.getTransactionById(id);
          } catch (RuntimeException failure) {
            transaction = null;
          }
          callback.onResult(transaction);
        });
  }

  public interface Completion {
    void done(boolean success);
  }

  /** A notification failure must never turn a committed write into a retry. */
  public void write(Transaction row, boolean remove, Completion callback) {
    executorService.execute(
        () -> {
          try {
            com.fincket.app.data.database.AppDatabase db =
                com.fincket.app.data.database.AppDatabase.getInstance(appContext);
            db.runInTransaction(
                () -> {
                  if (remove) {
                    db.receiptDao().unlinkTransaction(row.getId());
                    if (transactionDao.delete(row) != 1) throw new IllegalStateException();
                  } else {
                    if (db.categoryDao().getCategoryById(row.getCategoryId()) == null)
                      throw new IllegalStateException();
                    if (row.getId() == 0) {
                      if (transactionDao.insert(row) < 1) throw new IllegalStateException();
                    } else if (transactionDao.update(row) != 1) throw new IllegalStateException();
                  }
                });
          } catch (RuntimeException failure) {
            callback.done(false);
            return;
          }
          callback.done(true);
          refreshBudgetNotifications();
        });
  }

  public void getPeriodExpenses(String start, String end, MonthlyAmountCallback callback) {
    executorService.execute(
        () ->
            callback.onResult(
                com.fincket.app.util.FinanceMath.sumMinor(
                    transactionDao.getPeriodExpenseAmounts(start, end))));
  }

  public void getMonthlyExpenses(String yearMonth, MonthlyAmountCallback callback) {

    executorService.execute(
        () -> {
          double amount =
              com.fincket.app.util.FinanceMath.sumMinor(
                  transactionDao.getMonthlyExpenseAmounts(yearMonth));

          callback.onResult(amount);
        });
  }

  public void getMonthlyIncome(String yearMonth, MonthlyAmountCallback callback) {

    executorService.execute(
        () -> {
          double amount =
              com.fincket.app.util.FinanceMath.sumMinor(
                  transactionDao.getMonthlyIncomeAmounts(yearMonth));

          callback.onResult(amount);
        });
  }

  public interface TransactionCallback {

    void onResult(Transaction transaction);
  }

  public interface MonthlyAmountCallback {

    void onResult(double amount);
  }

  public void getTransactionCountForDate(String date, TransactionCountCallback callback) {

    executorService.execute(
        () -> {
          int count = transactionDao.getTransactionCountForDate(date);

          callback.onResult(count);
        });
  }

  public interface TransactionCountCallback {

    void onResult(int count);
  }
}
