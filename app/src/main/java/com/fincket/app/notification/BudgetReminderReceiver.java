package com.fincket.app.notification;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.util.BudgetPeriod;
import com.fincket.app.util.BudgetPolicy;

public class BudgetReminderReceiver extends BroadcastReceiver {

  @Override
  public void onReceive(Context context, Intent intent) {

    Context applicationContext = context.getApplicationContext();

    PendingResult pending = goAsync();
    com.fincket.app.FincketApp.WRITES.execute(
        () -> {
          try {
            AppDatabase database = AppDatabase.getInstance(applicationContext);

            BudgetPeriod requested = BudgetPeriod.current(BudgetPeriod.persian(applicationContext));
            // Do not invite a new budget that cannot be saved, even if only part of
            // this month overlaps a budget from the other calendar.
            if (BudgetPolicy.collision(requested, 0, database.budgetDao().snapshot()) == null) {
              BudgetNotificationHelper.showBudgetReminder(applicationContext);
            }
          } catch (Exception e) {
            android.util.Log.e("BudgetReminder", "Reminder failed");
          } finally {
            try {
              BudgetReminderScheduler.scheduleReminder(applicationContext);
            } finally {
              pending.finish();
            }
          }
        });
  }
}
