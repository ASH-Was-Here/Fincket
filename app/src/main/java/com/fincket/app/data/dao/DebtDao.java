package com.fincket.app.data.dao;

import androidx.lifecycle.LiveData;
import androidx.room.*;
import com.fincket.app.data.entity.*;
import java.util.List;

@Dao
public interface DebtDao {
  @Query("SELECT * FROM debts ORDER BY dueDate,id")
  LiveData<List<Debt>> debts();

  @Query("SELECT * FROM debt_payments ORDER BY date DESC,id DESC")
  LiveData<List<DebtPayment>> payments();

  @Query(
      "SELECT * FROM debts WHERE total > (SELECT COALESCE(SUM(amount),0) FROM debt_payments WHERE"
          + " debtId=debts.id)")
  List<Debt> activeForReminders();

  @Query("SELECT * FROM debts WHERE id=:id")
  Debt find(long id);

  @Query("SELECT COALESCE(SUM(amount),0) FROM debt_payments WHERE debtId=:id")
  long paid(long id);

  @Insert
  long insert(Debt d);

  @Update
  int update(Debt d);

  @Delete
  int delete(Debt d);

  @Insert
  long insertPayment(DebtPayment p);

  @Delete
  int deletePayment(DebtPayment p);
}
