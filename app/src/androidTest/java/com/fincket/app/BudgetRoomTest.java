package com.fincket.app;

import static org.junit.Assert.*;

import androidx.room.Room;
import androidx.test.platform.app.InstrumentationRegistry;
import com.fincket.app.data.dao.BudgetDao;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.Budget;
import java.util.concurrent.*;
import org.junit.Test;

public class BudgetRoomTest {
  @Test
  public void concurrentInsertAndRejectedEdit() throws Exception {
    AppDatabase db =
        Room.inMemoryDatabaseBuilder(
                InstrumentationRegistry.getInstrumentation().getTargetContext(), AppDatabase.class)
            .build();
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      BudgetDao dao = db.budgetDao();
      CountDownLatch start = new CountDownLatch(1);
      Future<Budget> first =
          pool.submit(
              () -> {
                start.await();
                return dao.save(new Budget(10, 1, 1405));
              });
      Future<Budget> second =
          pool.submit(
              () -> {
                start.await();
                return dao.save(new Budget(20, 4, 2026));
              });
      start.countDown();
      assertTrue(
          (first.get(10, TimeUnit.SECONDS) == null) ^ (second.get(10, TimeUnit.SECONDS) == null));
      assertEquals(1, dao.snapshot().size());
      Budget winner = dao.snapshot().get(0);
      winner.setAmount(50);
      assertNull(dao.save(winner));
      assertNull(dao.save(new Budget(12, 7, 2026)));
      Budget edit = dao.getBudgetForMonth(7, 2026);
      edit.setYear(winner.getYear() == 1405 ? 2026 : 1405);
      edit.setMonth(winner.getYear() == 1405 ? 4 : 1);
      edit.setAmount(99);
      assertNotNull(dao.save(edit));
      assertEquals(12, dao.getBudgetForMonth(7, 2026).getAmount(), 0);
      assertEquals(50, dao.getBudgetForMonth(winner.getMonth(), winner.getYear()).getAmount(), 0);
      assertEquals(2, dao.snapshot().size());
    } finally {
      pool.shutdownNow();
      db.close();
    }
  }
}
