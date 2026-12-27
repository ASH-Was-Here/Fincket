package com.fincket.app.viewmodel;

import android.app.Application;
import android.net.Uri;
import androidx.lifecycle.*;
import com.fincket.app.FincketApp;
import com.fincket.app.R;
import com.fincket.app.notification.*;
import com.fincket.app.util.*;
import java.io.*;
import java.security.GeneralSecurityException;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONException;

/** Keeps a single file operation alive across rotation. No password is serialized. */
public class BackupViewModel extends AndroidViewModel {
  private static final AtomicBoolean ACTIVE = new AtomicBoolean();
  private final MutableLiveData<Integer> result = new MutableLiveData<>(R.string.backup_info);
  private char[] password;

  public BackupViewModel(Application app) {
    super(app);
  }

  public LiveData<Integer> status() {
    return result;
  }

  public void clear() {
    if (password != null) Arrays.fill(password, '\0');
    password = null;
  }

  public void stage(char[] value) {
    clear();
    password = value;
  }

  @Override
  protected void onCleared() {
    clear();
  }

  public void run(Uri uri, boolean restoring) {
    char[] p = password;
    password = null;
    if (uri == null || p == null || !ACTIVE.compareAndSet(false, true)) {
      if (p != null) Arrays.fill(p, '\0');
      if (uri != null) result.setValue(p == null ? R.string.backup_retry : R.string.operation_busy);
      return;
    }
    result.setValue(R.string.backup_working);
    Application app = getApplication();
    FincketApp.WRITES.execute(
        () -> {
          int message = R.string.backup_done;
          try {
            if (restoring) {
              byte[] data =
                  LocalBackup.read(
                      app.getContentResolver().openInputStream(uri), BackupCrypto.LIMIT + 48);
              LocalBackup.restore(app, data, p);
              try {
                app.getSystemService(android.app.NotificationManager.class).cancelAll();
                SmartReminder.schedule(app);
                BudgetReminderScheduler.scheduleReminder(app);
                TransactionReminderScheduler.scheduleReminder(app);
              } catch (RuntimeException failure) {
                message = R.string.restore_alarm_error;
              }
            } else {
              byte[] data = LocalBackup.exportData(app, p);
              try (OutputStream out = app.getContentResolver().openOutputStream(uri, "wt")) {
                if (out == null) throw new IOException();
                out.write(data);
                out.flush();
              }
            }
          } catch (LocalBackup.Version e) {
            message = R.string.backup_version;
          } catch (LocalBackup.TooLarge e) {
            message = R.string.backup_large;
          } catch (LocalBackup.RecoveryRequired e) {
            message = R.string.backup_pending;
          } catch (LocalBackup.Invalid | JSONException | IllegalArgumentException e) {
            message = R.string.backup_invalid;
          } catch (GeneralSecurityException e) {
            message = restoring ? R.string.backup_auth : R.string.backup_crypto_error;
          } catch (SecurityException e) {
            message = R.string.file_permission;
          } catch (IOException e) {
            message = R.string.file_io;
          } catch (OutOfMemoryError e) {
            message = R.string.backup_large;
          } catch (Exception e) {
            message = R.string.backup_error;
          } finally {
            Arrays.fill(p, '\0');
            ACTIVE.set(false);
          }
          result.postValue(message);
        });
  }
}
