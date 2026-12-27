package com.fincket.app.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.Budget;
import com.fincket.app.data.repository.BudgetRepository;
import com.fincket.app.data.repository.TransactionRepository;
import java.util.List;

public class BudgetViewModel extends AndroidViewModel {

  private final BudgetRepository budgetRepository;

  private final TransactionRepository transactionRepository;

  private final LiveData<List<Budget>> allBudgets;

  public BudgetViewModel(@NonNull Application application) {

    super(application);

    AppDatabase database = AppDatabase.getInstance(application);

    budgetRepository = new BudgetRepository(application, database.budgetDao());

    transactionRepository = new TransactionRepository(application, database.transactionDao());

    allBudgets = budgetRepository.getAllBudgets();
  }

  public LiveData<List<Budget>> getAllBudgets() {

    return allBudgets;
  }

  public void getBudgetForMonth(int month, int year, BudgetCallback callback) {

    budgetRepository.getBudgetForMonth(month, year, callback::onResult);
  }

  public void insert(Budget budget, SaveCallback callback) {

    budgetRepository.insert(budget, callback::onResult);
  }

  public void update(Budget budget, SaveCallback callback) {

    budgetRepository.update(budget, callback::onResult);
  }

  public void delete(Budget budget, DeleteCallback callback) {

    budgetRepository.delete(budget, callback::onResult);
  }

  public void getMonthlyExpenses(
      String yearMonth, TransactionRepository.MonthlyAmountCallback callback) {

    transactionRepository.getMonthlyExpenses(yearMonth, callback);
  }

  public void getMonthlyIncome(
      String yearMonth, TransactionRepository.MonthlyAmountCallback callback) {

    transactionRepository.getMonthlyIncome(yearMonth, callback);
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

  public interface DeleteCallbackUnused {}
}
