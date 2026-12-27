package com.fincket.app;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.lifecycle.MutableLiveData;
import com.fincket.app.data.database.AppDatabase;
import java.util.concurrent.*;

/** Serializes ledger writes and gates the UI until storage and interrupted restores are ready. */
public final class FincketApp extends Application {
  public static final ExecutorService WRITES = Executors.newSingleThreadExecutor();
  public static final MutableLiveData<Boolean> ready = new MutableLiveData<>();
  public static volatile long revision;
  public static volatile int uiVersion;

  public static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("appearance", MODE_PRIVATE);
  }

  public static boolean discreet(Context c) {
    return prefs(c).getBoolean("private", false) || prefs(c).getBoolean("lock", false);
  }

  public static void applyTheme(Context c) {
    int mode = prefs(c).getInt("theme", 0);
    AppCompatDelegate.setDefaultNightMode(
        mode == 1
            ? AppCompatDelegate.MODE_NIGHT_NO
            : mode == 2
                ? AppCompatDelegate.MODE_NIGHT_YES
                : AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
  }

  @Override
  public void onCreate() {
    super.onCreate();
    applyTheme(this);
    WRITES.execute(
        () -> {
          try {
            AppDatabase database = AppDatabase.getInstance(this);
            androidx.sqlite.db.SupportSQLiteDatabase db =
                database.getOpenHelper().getWritableDatabase();
            com.fincket.app.util.ReceiptImages.importLegacy(this, db);
            ready.postValue(true);
          } catch (RuntimeException | LinkageError failure) {
            ready.postValue(false);
          }
        });
  }
}
