package com.fincket.app.notification;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

public class BudgetReminderScheduler {

  private static final int REQUEST_CODE = 2001;

  public static void scheduleReminder(Context context) {

    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

    if (alarmManager == null) {
      return;
    }

    Intent intent = new Intent(context, BudgetReminderReceiver.class);

    PendingIntent pendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

    long triggerTime = com.fincket.app.util.BudgetPeriod.nextReminder(context);

    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
  }
}
