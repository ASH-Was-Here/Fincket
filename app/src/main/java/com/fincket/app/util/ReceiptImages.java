package com.fincket.app.util;

import android.database.Cursor;
import androidx.sqlite.db.SupportSQLiteDatabase;
import java.io.ByteArrayOutputStream;
import java.security.*;
import java.util.*;

public final class ReceiptImages {
  public static final int LIMIT = 20 * 1024 * 1024;
  private static final int CHUNK = 256 * 1024;

  private ReceiptImages() {}

  /**
   * For an in-place schema upgrade, copy a legacy private JPEG only after checking its identity. A
   * committed copy is required before removing any original.
   */
  public static void importLegacy(android.content.Context c, SupportSQLiteDatabase db) {
    java.io.File dir = new java.io.File(c.getFilesDir(), "receipts");
    if (!dir.isDirectory()) return;
    try (Cursor rows = db.query("SELECT id,imagePath,imageHash FROM receipts")) {
      while (rows.moveToNext()) {
        long id = rows.getLong(0);
        String name = new java.io.File(rows.getString(1)).getName();
        if (!name.matches("[A-Za-z0-9_-]+[.]jpg")) continue;
        java.io.File file = new java.io.File(dir, name);
        if (!file.isFile()) continue;
        try {
          byte[] saved = read(db, id);
          if (saved.length == 0) {
            byte[] bytes = LocalBackup.read(new java.io.FileInputStream(file), LIMIT);
            if (!digest(bytes).equalsIgnoreCase(rows.getString(2))) continue;
            db.beginTransaction();
            try {
              store(db, id, bytes);
              db.setTransactionSuccessful();
            } finally {
              db.endTransaction();
            }
            saved = read(db, id);
          }
          if (digest(saved).equalsIgnoreCase(rows.getString(2))) file.delete();
        } catch (java.io.IOException absent) {
          /* Leave unreadable sources untouched. */
        }
      }
    }
  }

  public static String digest(byte[] jpeg) {
    try {
      byte[] value = MessageDigest.getInstance("SHA-256").digest(jpeg);
      StringBuilder hex = new StringBuilder();
      for (byte b : value) hex.append(String.format(Locale.ROOT, "%02x", b));
      return hex.toString();
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Call from the same transaction that inserts the parent receipt. */
  public static void store(SupportSQLiteDatabase db, long id, byte[] jpg) {
    if (jpg.length == 0 || jpg.length > LIMIT) throw new IllegalArgumentException();
    for (int pos = 0; pos < jpg.length; pos += CHUNK) {
      db.execSQL(
          "INSERT INTO receipt_parts(receiptId,part,content) VALUES (?,?,?)",
          new Object[] {
            id, pos / CHUNK, Arrays.copyOfRange(jpg, pos, Math.min(pos + CHUNK, jpg.length))
          });
    }
  }

  public static byte[] read(SupportSQLiteDatabase db, long id) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    try (Cursor cursor =
        db.query(
            "SELECT part,content FROM receipt_parts WHERE receiptId=? ORDER BY part",
            new Object[] {id})) {
      int i = 0;
      while (cursor.moveToNext()) {
        byte[] chunk = cursor.getBlob(1);
        if (cursor.getInt(0) != i++ || out.size() > LIMIT - chunk.length)
          throw new IllegalStateException();
        out.write(chunk, 0, chunk.length);
      }
    }
    return out.toByteArray();
  }
}
