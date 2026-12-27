package com.fincket.app.util;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.util.Base64;
import androidx.sqlite.db.SupportSQLiteDatabase;
import com.fincket.app.FincketApp;
import com.fincket.app.data.database.AppDatabase;
import java.io.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;

/**
 * Schema 11 writes the ledger and all image chunks in one Room transaction. Schema 10 archives keep
 * their original PFB1 envelope and major-unit balances.
 */
public final class LocalBackup {
  private static final String[] TABLES = {
    "categories",
    "transactions",
    "budgets",
    "debts",
    "debt_payments",
    "financial_goals",
    "goal_contributions",
    "receipts"
  };
  private static final String[] PREFS = {
    "smart_reminders", "settlement_plan", "budget_calendar", "exchange_rate"
  };

  private LocalBackup() {}

  public static class Invalid extends IOException {}

  public static class TooLarge extends IOException {}

  public static class Version extends IOException {}

  public static class RecoveryRequired extends IOException {}

  public static byte[] read(InputStream in, int limit) throws IOException {
    if (in == null) throw new IOException();
    try (InputStream source = in;
        ByteArrayOutputStream out = new ByteArrayOutputStream()) {
      byte[] b = new byte[8192];
      int n;
      while ((n = source.read(b)) != -1) {
        if (out.size() > limit - n) throw new TooLarge();
        out.write(b, 0, n);
      }
      return out.toByteArray();
    }
  }

  private static JSONObject snapshot(Context c) throws JSONException {
    JSONObject groups = new JSONObject();
    for (String p : PREFS) {
      JSONObject values = new JSONObject();
      for (Map.Entry<String, ?> entry : c.getSharedPreferences(p, 0).getAll().entrySet()) {
        Object v = entry.getValue();
        values.put(
            entry.getKey(),
            new JSONObject().put("type", v.getClass().getSimpleName()).put("value", v));
      }
      groups.put(p, values);
    }
    return groups;
  }

  private static List<SharedPreferences.Editor> prepare(Context c, JSONObject prefs)
      throws Exception {
    List<SharedPreferences.Editor> edits = new ArrayList<>();
    for (String p : PREFS) {
      JSONObject values = prefs.getJSONObject(p);
      SharedPreferences.Editor ed = c.getSharedPreferences(p, 0).edit().clear();
      Iterator<String> keys = values.keys();
      while (keys.hasNext()) {
        String k = keys.next();
        JSONObject obj = values.getJSONObject(k);
        String type = obj.getString("type");
        Object v = obj.get("value");
        boolean flag = k.matches("enabled[0-6]|sent:.+|accrue|persian");
        boolean date = k.matches("saving:[0-9]+:anchor|installment:[0-9]+");
        if (flag && type.equals("Boolean") && v instanceof Boolean) ed.putBoolean(k, (Boolean) v);
        else if (k.equals("time")
            && type.equals("Long")
            && v instanceof Number
            && obj.getLong("value") >= 0) ed.putLong(k, obj.getLong("value"));
        else if (type.equals("String") && v instanceof String) {
          String s = (String) v;
          if (date) DateKey.normalize(s);
          else if (k.equals("rial")) {
            if (!s.matches("[1-9][0-9]{0,14}")) throw new Invalid();
          } else if (k.equals("budget")) {
            DebtMath.parse(s);
          } else throw new Invalid();
          ed.putString(k, s);
        } else if (type.equals("Integer") && v instanceof Number) {
          int max =
              k.equals("hour")
                  ? 23
                  : k.equals("minute")
                      ? 59
                      : k.equals("days")
                          ? 7
                          : k.equals("method") ? 2 : k.matches("saving:[0-9]+") ? 3 : -1;
          int n = obj.getInt("value");
          if (n < 0 || n > max || n != obj.getDouble("value")) throw new Invalid();
          ed.putInt(k, n);
        } else throw new Invalid();
      }
      edits.add(ed);
    }
    return edits;
  }

  private static void apply(List<SharedPreferences.Editor> edits) throws IOException {
    for (SharedPreferences.Editor editor : edits) if (!editor.commit()) throw new IOException();
  }

  /**
   * The journal is committed before replacing preferences. Only a successful ledger commit discards
   * it. A process kill at any other point restores the old settings.
   */
  public static synchronized void recover(Context c, SupportSQLiteDatabase db) {
    db.execSQL(
        "CREATE TABLE IF NOT EXISTS restore_journal (id INTEGER PRIMARY KEY, payload TEXT NOT"
            + " NULL)");
    String payload = null;
    try (Cursor cur = db.query("SELECT payload FROM restore_journal WHERE id=1")) {
      if (cur.moveToFirst()) payload = cur.getString(0);
    }
    if (payload != null)
      try {
        apply(prepare(c, new JSONObject(payload)));
        db.execSQL("DELETE FROM restore_journal");
      } catch (Exception e) {
        throw new IllegalStateException("Settings recovery pending", e);
      }
  }

  private static JSONObject row(Cursor cur) throws Exception {
    JSONObject row = new JSONObject();
    for (int i = 0; i < cur.getColumnCount(); i++) {
      Object v;
      switch (cur.getType(i)) {
        case Cursor.FIELD_TYPE_NULL:
          v = JSONObject.NULL;
          break;
        case Cursor.FIELD_TYPE_INTEGER:
          v = cur.getLong(i);
          break;
        case Cursor.FIELD_TYPE_FLOAT:
          v = cur.getDouble(i);
          break;
        default:
          v = cur.getString(i);
      }
      row.put(cur.getColumnName(i), v);
    }
    return row;
  }

  public static synchronized byte[] exportData(Context c, char[] password) throws Exception {
    JSONObject tables = new JSONObject(), images = new JSONObject();
    SupportSQLiteDatabase db = AppDatabase.getInstance(c).getOpenHelper().getWritableDatabase();
    long size = 0, imageSize = 0;
    db.beginTransaction();
    try {
      for (String table : TABLES) {
        JSONArray rows = new JSONArray();
        try (Cursor cur = db.query("SELECT * FROM " + table)) {
          while (cur.moveToNext()) {
            JSONObject row = row(cur);
            if (table.equals("receipts")) {
              String name = new File(row.getString("imagePath")).getName();
              byte[] bytes = ReceiptImages.read(db, row.getLong("id"));
              if (bytes.length == 0
                  || !ReceiptImages.digest(bytes).equalsIgnoreCase(row.getString("imageHash")))
                throw new Invalid();
              imageSize += bytes.length;
              if (imageSize > ReceiptImages.LIMIT) throw new TooLarge();
              String encoded = Base64.encodeToString(bytes, Base64.NO_WRAP);
              images.put(name, encoded);
              row.put("imagePath", name);
              size += encoded.length();
            }
            rows.put(row);
            size += row.toString().getBytes(StandardCharsets.UTF_8).length;
            if (size > BackupCrypto.LIMIT) throw new TooLarge();
          }
        }
        tables.put(table, rows);
      }
      db.setTransactionSuccessful();
    } finally {
      db.endTransaction();
    }
    JSONObject root =
        new JSONObject()
            .put("version", 11)
            .put("tables", tables)
            .put("prefs", snapshot(c))
            .put("images", images);
    byte[] data = root.toString().getBytes(StandardCharsets.UTF_8);
    try {
      if (data.length > BackupCrypto.LIMIT) throw new TooLarge();
      return BackupCrypto.encrypt(data, password);
    } finally {
      Arrays.fill(data, (byte) 0);
    }
  }

  private static void require(boolean valid) throws Invalid {
    if (!valid) throw new Invalid();
  }

  static void validate(String table, JSONObject r, int version) throws Exception {
    require(r.getLong("id") > 0);
    if (table.equals("budgets") || table.equals("transactions")) {
      if (version == 10) {
        Object v = r.remove("amount");
        require(v instanceof Number && !r.has("amountMinor"));
        r.put("amountMinor", FinanceMath.minor(new BigDecimal(v.toString())));
      }
      long n = r.getLong("amountMinor");
      require(n > 0 && n <= 1000000000000000L);
      if (table.equals("budgets"))
        require(
            r.getInt("year") >= 1
                && r.getInt("year") < 9999
                && r.getInt("month") >= 1
                && r.getInt("month") <= 12);
      else {
        require(r.getString("type").matches("Expense|Income"));
        DateKey.normalize(r.getString("date"));
      }
    }
    if (table.equals("categories"))
      require(!r.isNull("name") && !r.getString("name").trim().isEmpty());
    if (table.equals("financial_goals") || table.equals("debts")) {
      long n = r.getLong(table.equals("debts") ? "total" : "target");
      require(n > 0 && n <= 1000000000000000L);
      if (!r.getString("dueDate").isEmpty()) DateKey.normalize(r.getString("dueDate"));
      if (table.equals("debts"))
        require(
            r.getString("kind").matches("DEBT|LOAN|RECEIVABLE")
                && r.getDouble("annualRate") >= 0
                && Double.isFinite(r.getDouble("annualRate"))
                && r.getLong("installment") >= 0
                && r.getInt("installments") >= 0);
    }
    if (table.equals("debt_payments") || table.equals("goal_contributions")) {
      long v = r.getLong("amount");
      require(v != 0 && v <= 1000000000000000L && v >= -1000000000000000L);
      if (table.equals("debt_payments")) require(v > 0);
      DateKey.normalize(r.getString("date"));
    }
  }

  static void load(SupportSQLiteDatabase db, JSONObject tables, JSONObject images, int version)
      throws Exception {
    long imageBytes = 0;
    for (int i = TABLES.length - 1; i >= 0; i--) db.execSQL("DELETE FROM " + TABLES[i]);
    for (String table : TABLES) {
      Map<String, String> columns = new HashMap<>();
      try (Cursor cur = db.query("PRAGMA table_info(" + table + ")")) {
        while (cur.moveToNext()) columns.put(cur.getString(1), cur.getString(2));
      }
      JSONArray rows = tables.getJSONArray(table);
      for (int i = 0; i < rows.length(); i++) {
        JSONObject row = rows.getJSONObject(i);
        validate(table, row, version);
        ContentValues cv = new ContentValues();
        require(row.length() == columns.size());
        byte[] jpeg = null;
        if (table.equals("receipts")) {
          String old = row.getString("imagePath");
          require(old.matches("[a-zA-Z0-9_.-]{1,160}") && images.has(old));
          jpeg = Base64.decode(images.getString(old), Base64.NO_WRAP);
          imageBytes += jpeg.length;
          if (imageBytes > ReceiptImages.LIMIT) throw new TooLarge();
          require(
              jpeg.length > 0
                  && ReceiptImages.digest(jpeg).equalsIgnoreCase(row.getString("imageHash")));
          row.put("imagePath", "receipt_" + UUID.randomUUID() + ".jpg");
          images.remove(old);
        }
        for (String k : columns.keySet()) {
          Object v = row.get(k);
          String type = columns.get(k);
          if (v == JSONObject.NULL) {
            require(
                k.equals("description")
                    || table.equals("receipts")
                        && k.matches("shop|amount|currency|date|rawText|suggestedCategory"));
            cv.putNull(k);
          } else if ("INTEGER".equals(type)) {
            require(v instanceof Integer || v instanceof Long);
            long n = ((Number) v).longValue();
            if (!k.matches("amount|amountMinor|total|target|installment|createdAt|debtId|goalId")
                && !(k.equals("id")
                    && table.matches("debts|debt_payments|financial_goals|goal_contributions")))
              require(n == (int) n);
            cv.put(k, n);
          } else if ("REAL".equals(type) && v instanceof Number)
            cv.put(k, ((Number) v).doubleValue());
          else if ("TEXT".equals(type) && v instanceof String) cv.put(k, (String) v);
          else throw new Invalid();
        }
        long id = db.insert(table, SQLiteDatabase.CONFLICT_ABORT, cv);
        require(id == row.getLong("id"));
        if (jpeg != null) ReceiptImages.store(db, id, jpeg);
      }
    }
    require(images.length() == 0);
    for (String q :
        new String[] {
          "PRAGMA foreign_key_check",
          "SELECT 1 FROM debts WHERE total<(SELECT SUM(amount) FROM debt_payments WHERE"
              + " debtId=debts.id)",
          "SELECT 1 FROM goal_contributions GROUP BY goalId HAVING SUM(amount)<0 OR"
              + " SUM(amount)>1000000000000000",
          "SELECT 1 FROM receipts WHERE transactionId>0 AND NOT EXISTS(SELECT 1 FROM transactions"
              + " WHERE transactions.id=receipts.transactionId)"
        }) {
      try (Cursor cur = db.query(q)) {
        require(!cur.moveToFirst());
      }
    }
  }

  public static synchronized void restore(Context c, byte[] encrypted, char[] password)
      throws Exception {
    byte[] bytes = BackupCrypto.decrypt(encrypted, password);
    JSONObject root;
    try {
      root = new JSONObject(new String(bytes, StandardCharsets.UTF_8));
    } finally {
      Arrays.fill(bytes, (byte) 0);
    }
    int version = root.getInt("version");
    if (version != 10 && version != 11) throw new Version();
    replace(
        c,
        root.getJSONObject("tables"),
        root.getJSONObject("images"),
        root.getJSONObject("prefs"),
        version);
  }

  private static void replace(
      Context c, JSONObject tables, JSONObject images, JSONObject prefs, int version)
      throws Exception {
    AppDatabase room = AppDatabase.getInstance(c);
    SupportSQLiteDatabase db = room.getOpenHelper().getWritableDatabase();
    recover(c, db);
    List<SharedPreferences.Editor> edits = prepare(c, prefs);
    String previous = snapshot(c).toString();
    if (previous.length() > 500000 || prefs.toString().length() > 500000) throw new TooLarge();
    db.execSQL("INSERT INTO restore_journal VALUES (1,?)", new Object[] {previous});
    try {
      room.runInTransaction(
          () -> {
            try {
              load(db, tables, images, version);
              apply(edits);
              db.execSQL("DELETE FROM restore_journal");
            } catch (Exception failure) {
              throw new IllegalStateException(failure);
            }
          });
      FincketApp.revision++;
      FincketApp.uiVersion++;
    } catch (RuntimeException failure) {
      try {
        recover(c, db);
      } catch (RuntimeException pending) {
        throw new RecoveryRequired();
      }
      if (failure.getCause() instanceof Exception) throw (Exception) failure.getCause();
      throw failure;
    }
  }
}
