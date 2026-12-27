package com.fincket.app.viewmodel;

import android.app.Application;
import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.Transaction;
import com.fincket.app.data.repository.TransactionRepository;
import java.util.List;

public class TransactionViewModel extends AndroidViewModel {

  private final TransactionRepository repository;

  private final LiveData<List<Transaction>> allTransactions;

  public TransactionViewModel(@NonNull Application application) {

    super(application);

    AppDatabase database = AppDatabase.getInstance(application);
    repository = new TransactionRepository(application, database.transactionDao());

    allTransactions = repository.getAllTransactions();
  }

  public LiveData<List<Transaction>> getAllTransactions() {

    return allTransactions;
  }

  public enum Write {
    IDLE,
    PENDING,
    CREATED,
    UPDATED,
    DELETED,
    FAILED
  }

  private final androidx.lifecycle.MutableLiveData<Write> result =
      new androidx.lifecycle.MutableLiveData<>(Write.IDLE);

  public LiveData<Write> writeState() {
    return result;
  }

  public boolean busy() {
    return result.getValue() == Write.PENDING;
  }

  public void consumed() {
    result.setValue(Write.IDLE);
  }

  public void delete(Transaction row) {
    submit(row, true);
  }

  public void save(Transaction row) {
    submit(row, false);
  }

  private void submit(Transaction row, boolean remove) {
    if (result.getValue() != Write.IDLE) return;
    Write success = remove ? Write.DELETED : row.getId() == 0 ? Write.CREATED : Write.UPDATED;
    result.setValue(Write.PENDING);
    repository.write(row, remove, ok -> result.postValue(ok ? success : Write.FAILED));
  }

  public void getPeriodExpenses(
      String start, String end, TransactionRepository.MonthlyAmountCallback callback) {
    repository.getPeriodExpenses(start, end, callback);
  }

  public void getMonthlyExpenses(
      String yearMonth, TransactionRepository.MonthlyAmountCallback callback) {

    repository.getMonthlyExpenses(yearMonth, callback);
  }

  public void getMonthlyIncome(
      String yearMonth, TransactionRepository.MonthlyAmountCallback callback) {

    repository.getMonthlyIncome(yearMonth, callback);
  }

  public void getTransactionById(int id, TransactionCallback callback) {

    repository.getTransactionById(
        id,
        transaction -> {
          callback.onResult(transaction);
        });
  }

  public interface TransactionCallback {

    void onResult(Transaction transaction);
  }
}
