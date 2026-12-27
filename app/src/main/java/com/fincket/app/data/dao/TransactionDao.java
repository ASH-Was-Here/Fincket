package com.fincket.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;
import com.fincket.app.data.entity.Transaction;
import java.util.List;

@Dao
public interface TransactionDao {

  @Insert
  long insert(Transaction transaction);

  @Update
  int update(Transaction transaction);

  @Delete
  int delete(Transaction transaction);

  @Query("SELECT * FROM transactions ORDER BY date DESC, id DESC")
  LiveData<List<Transaction>> getAllTransactions();

  @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
  Transaction getTransactionById(int id);

  @Query(
      "SELECT amountMinor "
          + "FROM transactions "
          + "WHERE type = 'Expense' "
          + "AND date >= :yearMonth || '-01' AND date <= :yearMonth || '-31'")
  List<Long> getMonthlyExpenseAmounts(String yearMonth);

  @Query(
      "SELECT amountMinor "
          + "FROM transactions "
          + "WHERE type = 'Income' "
          + "AND date >= :yearMonth || '-01' AND date <= :yearMonth || '-31'")
  List<Long> getMonthlyIncomeAmounts(String yearMonth);

  @Query(
      "SELECT amountMinor FROM transactions WHERE type = 'Expense' AND date >= :start AND date <"
          + " :end")
  List<Long> getPeriodExpenseAmounts(String start, String end);

  @Query("SELECT COUNT(*) " + "FROM transactions " + "WHERE date = :date")
  int getTransactionCountForDate(String date);
}
