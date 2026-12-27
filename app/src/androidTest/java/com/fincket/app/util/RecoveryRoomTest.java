package com.fincket.app.util;

import static org.junit.Assert.*;

import android.content.Context;
import androidx.room.Room;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.test.platform.app.InstrumentationRegistry;
import com.fincket.app.data.database.AppDatabase;
import org.json.*;
import org.junit.Test;

/** Disposable in-memory Room instance. No changes to the installed user's ledger. */
public class RecoveryRoomTest {
  @Test
  public void oldArchiveAndRollback() throws Exception {
    Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
    AppDatabase room = Room.inMemoryDatabaseBuilder(c, AppDatabase.class).build();
    try {
      SupportSQLiteDatabase db = room.getOpenHelper().getWritableDatabase();
      JSONObject tables = new JSONObject();
      for (String table :
          new String[] {
            "categories",
            "transactions",
            "budgets",
            "debts",
            "debt_payments",
            "financial_goals",
            "goal_contributions",
            "receipts"
          }) tables.put(table, new JSONArray());
      tables.getJSONArray("categories").put(new JSONObject().put("id", 1).put("name", "Test"));
      tables
          .getJSONArray("transactions")
          .put(
              new JSONObject()
                  .put("id", 1)
                  .put("amount", 2.675)
                  .put("date", "2026-03-20")
                  .put("categoryId", 1)
                  .put("description", "")
                  .put("type", "Expense"));
      room.runInTransaction(
          () -> {
            LocalBackup.load(db, tables, new JSONObject(), 10);
            return true;
          });
      assertEquals(268, room.transactionDao().getTransactionById(1).getAmountMinor());
      tables.getJSONArray("transactions").getJSONObject(0).put("amountMinor", -1);
      try {
        room.runInTransaction(
            () -> {
              LocalBackup.load(db, tables, new JSONObject(), 11);
              return true;
            });
        fail();
      } catch (Exception expected) {
        assertEquals(268, room.transactionDao().getTransactionById(1).getAmountMinor());
      }
      byte[] image = new byte[600000];
      new java.util.Random(19).nextBytes(image);
      db.execSQL("INSERT INTO receipts (id,createdAt,transactionId) VALUES (9,0,-1)");
      ReceiptImages.store(db, 9, image);
      assertArrayEquals(image, ReceiptImages.read(db, 9));
      db.execSQL("DELETE FROM receipts WHERE id=9");
      assertEquals(0, ReceiptImages.read(db, 9).length);
    } finally {
      room.close();
    }
  }
}
