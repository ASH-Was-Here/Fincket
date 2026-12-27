package com.fincket.app.data.repository;

import android.os.Handler;
import android.os.Looper;
import com.fincket.app.data.dao.DebtDao;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.*;
import com.fincket.app.util.DebtMath;
import java.util.concurrent.*;

public class DebtRepository {
  private static final ExecutorService EXEC = com.fincket.app.FincketApp.WRITES;
  private final AppDatabase db;
  public final DebtDao dao;

  public DebtRepository(AppDatabase db) {
    this.db = db;
    dao = db.debtDao();
  }

  public interface Result {
    void done(boolean ok);
  }

  private void run(Runnable action, Result cb) {
    EXEC.execute(
        () -> {
          boolean ok = true;
          try {
            db.runInTransaction(action);
          } catch (RuntimeException e) {
            ok = false;
            android.util.Log.e("DebtRepository", "Debt operation failed");
          }
          final boolean result = ok;
          new Handler(Looper.getMainLooper()).post(() -> cb.done(result));
        });
  }

  public void save(Debt d, Result cb) {
    run(
        () -> {
          if (d.total <= 0 || d.total < dao.paid(d.id)) throw new IllegalArgumentException();
          if (d.id == 0) dao.insert(d);
          else {
            Debt old = dao.find(d.id);
            if (old == null || (!old.kind.equals(d.kind) && dao.paid(d.id) > 0))
              throw new IllegalArgumentException();
            if (dao.update(d) != 1) throw new IllegalStateException();
          }
        },
        cb);
  }

  public void pay(DebtPayment p, Result cb) {
    run(
        () -> {
          Debt d = dao.find(p.debtId);
          if (d == null || !DebtMath.canPay(d.total, dao.paid(d.id), p.amount))
            throw new IllegalArgumentException();
          dao.insertPayment(p);
        },
        cb);
  }

  public void delete(Debt d, Result cb) {
    run(() -> dao.delete(d), cb);
  }

  public void deletePayment(DebtPayment p, Result cb) {
    run(() -> dao.deletePayment(p), cb);
  }
}
