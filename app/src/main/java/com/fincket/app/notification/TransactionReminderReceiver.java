package com.fincket.app.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.fincket.app.data.database.AppDatabase;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class TransactionReminderReceiver extends BroadcastReceiver {

  @Override
  public void onReceive(Context context, Intent intent) {

    Context applicationContext = context.getApplicationContext();

    String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());

    PendingResult pending = goAsync();
    com.fincket.app.FincketApp.WRITES.execute(
        () -> {
          try {
            AppDatabase database = AppDatabase.getInstance(applicationContext);

            int transactionCount = database.transactionDao().getTransactionCountForDate(today);

            if (transactionCount == 0) {

              TransactionNotificationHelper.showTransactionReminder(applicationContext);
            }

          } catch (Exception e) {
            android.util.Log.e("TransactionReminder", "Reminder failed");
          } finally {
            try {
              TransactionReminderScheduler.scheduleReminder(applicationContext);
            } finally {
              pending.finish();
            }
          }
        });
  }
}
