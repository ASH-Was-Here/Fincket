package com.fincket.app.notification;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

public class TransactionReminderScheduler {

  private static final int REQUEST_CODE = 3001;

  public static void scheduleReminder(Context context) {

    AlarmManager alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);

    if (alarmManager == null) {
      return;
    }

    Intent intent = new Intent(context, TransactionReminderReceiver.class);

    PendingIntent pendingIntent =
        PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

    Calendar calendar = Calendar.getInstance(java.util.Locale.US);

    calendar.set(Calendar.HOUR_OF_DAY, 21);

    calendar.set(Calendar.MINUTE, 0);

    calendar.set(Calendar.SECOND, 0);

    calendar.set(Calendar.MILLISECOND, 0);

    /*
     * If 21:00 has already passed today,
     * schedule it for tomorrow.
     */
    if (calendar.getTimeInMillis() <= System.currentTimeMillis()) {

      calendar.add(Calendar.DAY_OF_MONTH, 1);
    }

    long triggerTime = calendar.getTimeInMillis();

    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pendingIntent);
  }
}
