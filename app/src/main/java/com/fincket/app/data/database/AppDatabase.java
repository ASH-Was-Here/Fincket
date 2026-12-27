package com.fincket.app.data.database;

import android.content.Context;
import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;
import com.fincket.app.data.dao.BudgetDao;
import com.fincket.app.data.dao.CategoryDao;
import com.fincket.app.data.dao.DebtDao;
import com.fincket.app.data.dao.FinancialGoalDao;
import com.fincket.app.data.dao.ReceiptDao;
import com.fincket.app.data.dao.TransactionDao;
import com.fincket.app.data.entity.Budget;
import com.fincket.app.data.entity.Category;
import com.fincket.app.data.entity.Debt;
import com.fincket.app.data.entity.DebtPayment;
import com.fincket.app.data.entity.FinancialGoal;
import com.fincket.app.data.entity.GoalContribution;
import com.fincket.app.data.entity.Receipt;
import com.fincket.app.data.entity.Transaction;

@Database(
    entities = {
      Transaction.class,
      Category.class,
      Budget.class,
      Debt.class,
      DebtPayment.class,
      FinancialGoal.class,
      GoalContribution.class,
      Receipt.class,
      com.fincket.app.data.entity.ReceiptPart.class
    },
    version = 11,
    exportSchema = true)
public abstract class AppDatabase extends RoomDatabase {

  public static final Migration MIGRATION_4_5 =
      new Migration(4, 5) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
          db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_date ON transactions(date)");
          db.execSQL(
              "CREATE INDEX IF NOT EXISTS index_transactions_type_date ON transactions(type,"
                  + " date)");
        }
      };

  public static final Migration MIGRATION_5_6 =
      new Migration(5, 6) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
          db.execSQL(
              "CREATE TABLE IF NOT EXISTS debts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,"
                  + " title TEXT NOT NULL, party TEXT NOT NULL, kind TEXT NOT NULL, dueDate TEXT"
                  + " NOT NULL, note TEXT NOT NULL, total INTEGER NOT NULL, installment INTEGER NOT"
                  + " NULL, installments INTEGER NOT NULL, annualRate REAL NOT NULL)");
          db.execSQL(
              "CREATE TABLE IF NOT EXISTS debt_payments (id INTEGER PRIMARY KEY AUTOINCREMENT NOT"
                  + " NULL, debtId INTEGER NOT NULL, amount INTEGER NOT NULL, date TEXT NOT NULL,"
                  + " FOREIGN KEY(debtId) REFERENCES debts(id) ON UPDATE NO ACTION ON DELETE"
                  + " CASCADE)");
          db.execSQL(
              "CREATE INDEX IF NOT EXISTS index_debt_payments_debtId ON debt_payments(debtId)");
        }
      };
  public static final Migration MIGRATION_6_7 =
      new Migration(6, 7) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
          db.execSQL(
              "CREATE TABLE IF NOT EXISTS financial_goals (id INTEGER PRIMARY KEY AUTOINCREMENT NOT"
                  + " NULL, title TEXT NOT NULL, dueDate TEXT NOT NULL, target INTEGER NOT NULL,"
                  + " category INTEGER NOT NULL, priority INTEGER NOT NULL)");
          db.execSQL(
              "CREATE TABLE IF NOT EXISTS goal_contributions (id INTEGER PRIMARY KEY AUTOINCREMENT"
                  + " NOT NULL, goalId INTEGER NOT NULL, amount INTEGER NOT NULL, date TEXT NOT"
                  + " NULL, FOREIGN KEY(goalId) REFERENCES financial_goals(id) ON UPDATE NO ACTION"
                  + " ON DELETE CASCADE)");
          db.execSQL(
              "CREATE INDEX IF NOT EXISTS index_goal_contributions_goalId ON"
                  + " goal_contributions(goalId)");
        }
      };
  public static final Migration MIGRATION_7_8 =
      new Migration(7, 8) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
          db.execSQL(
              "CREATE TABLE IF NOT EXISTS receipts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,"
                  + " imagePath TEXT NOT NULL, imageHash TEXT NOT NULL, shop TEXT NOT NULL, amount"
                  + " TEXT NOT NULL, currency TEXT NOT NULL, date TEXT NOT NULL, rawText TEXT NOT"
                  + " NULL, suggestedCategory TEXT NOT NULL, createdAt INTEGER NOT NULL,"
                  + " transactionId INTEGER NOT NULL)");
          db.execSQL(
              "CREATE UNIQUE INDEX IF NOT EXISTS index_receipts_imageHash ON receipts(imageHash)");
          db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_date ON receipts(date)");
          db.execSQL("CREATE INDEX IF NOT EXISTS index_receipts_shop ON receipts(shop)");
        }
      };
  public static final Migration MIGRATION_8_9 =
      new Migration(8, 9) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
          db.execSQL("ALTER TABLE financial_goals ADD COLUMN color INTEGER NOT NULL DEFAULT 0");
        }
      };
  public static final Migration MIGRATION_9_10 =
      new Migration(9, 10) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
          db.execSQL(
              "UPDATE receipts SET transactionId=-1 WHERE transactionId>0 AND NOT EXISTS (SELECT 1"
                  + " FROM transactions WHERE transactions.id=receipts.transactionId)");
        }
      };

  public abstract ReceiptDao receiptDao();

  public abstract FinancialGoalDao goalDao();

  public abstract DebtDao debtDao();

  /** Legacy major units are converted through decimal arithmetic, never binary SQL rounding. */
  public static final Migration MIGRATION_10_11 =
      new Migration(10, 11) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
          // Older migrations used NOT NULL for optional receipt metadata. Normalize both layouts.
          db.execSQL(
              "CREATE TABLE receipts_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,imagePath"
                  + " TEXT,imageHash TEXT,shop TEXT,amount TEXT,currency TEXT,date TEXT,rawText"
                  + " TEXT,suggestedCategory TEXT,createdAt INTEGER NOT NULL,transactionId INTEGER"
                  + " NOT NULL)");
          db.execSQL(
              "INSERT INTO receipts_new SELECT"
                  + " id,imagePath,imageHash,shop,amount,currency,date,rawText,suggestedCategory,createdAt,transactionId"
                  + " FROM receipts");
          db.execSQL("DROP TABLE receipts");
          db.execSQL("ALTER TABLE receipts_new RENAME TO receipts");
          db.execSQL("CREATE UNIQUE INDEX index_receipts_imageHash ON receipts(imageHash)");
          db.execSQL("CREATE INDEX index_receipts_date ON receipts(date)");
          db.execSQL("CREATE INDEX index_receipts_shop ON receipts(shop)");
          db.execSQL(
              "CREATE TABLE IF NOT EXISTS receipt_parts (receiptId INTEGER NOT NULL, part INTEGER"
                  + " NOT NULL, content BLOB NOT NULL, PRIMARY KEY(receiptId,part), FOREIGN"
                  + " KEY(receiptId) REFERENCES receipts(id) ON UPDATE NO ACTION ON DELETE"
                  + " CASCADE)");
          db.execSQL(
              "CREATE TABLE tx_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountMinor"
                  + " INTEGER NOT NULL, type TEXT, date TEXT, categoryId INTEGER NOT NULL,"
                  + " description TEXT)");
          db.execSQL(
              "CREATE TABLE budget_new (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, amountMinor"
                  + " INTEGER NOT NULL, month INTEGER NOT NULL, year INTEGER NOT NULL)");
          convert(db, "transactions", "tx_new", "type,date,categoryId,description");
          convert(db, "budgets", "budget_new", "month,year");
          db.execSQL("CREATE INDEX index_transactions_date ON transactions(date)");
          db.execSQL("CREATE INDEX index_transactions_type_date ON transactions(type,date)");
          db.execSQL("CREATE UNIQUE INDEX index_budgets_month_year ON budgets(month,year)");
        }

        private void convert(SupportSQLiteDatabase db, String old, String target, String columns) {
          try (android.database.Cursor rows = db.query("SELECT id,amount FROM " + old)) {
            while (rows.moveToNext()) {
              long money =
                  com.fincket.app.util.FinanceMath.minor(
                      java.math.BigDecimal.valueOf(rows.getDouble(1)));
              db.execSQL(
                  "INSERT INTO "
                      + target
                      + " SELECT id,?,"
                      + columns
                      + " FROM "
                      + old
                      + " WHERE id=?",
                  new Object[] {money, rows.getLong(0)});
            }
          }
          db.execSQL("DROP TABLE " + old);
          db.execSQL("ALTER TABLE " + target + " RENAME TO " + old);
        }
      };

  private static volatile AppDatabase INSTANCE;

  public abstract TransactionDao transactionDao();

  public abstract CategoryDao categoryDao();

  public abstract BudgetDao budgetDao();

  public static AppDatabase getInstance(Context context) {

    if (INSTANCE == null) {

      synchronized (AppDatabase.class) {
        if (INSTANCE == null) {

          Context app = context.getApplicationContext();
          INSTANCE =
              Room.databaseBuilder(context.getApplicationContext(), AppDatabase.class, "fincket.db")
                  .openHelperFactory(PrivateDatabase.factory(context.getApplicationContext()))
                  .addCallback(
                      new Callback() {
                        @Override
                        public void onOpen(@NonNull SupportSQLiteDatabase db) {
                          com.fincket.app.util.LocalBackup.recover(app, db);
                        }
                      })
                  .addMigrations(
                      MIGRATION_4_5,
                      MIGRATION_5_6,
                      MIGRATION_6_7,
                      MIGRATION_7_8,
                      MIGRATION_8_9,
                      MIGRATION_9_10,
                      MIGRATION_10_11)
                  .build();
        }
      }
    }

    return INSTANCE;
  }
}
