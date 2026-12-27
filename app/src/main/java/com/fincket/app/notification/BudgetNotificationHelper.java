package com.fincket.app.notification;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import com.fincket.app.R;

public class BudgetNotificationHelper {

  private static final String CHANNEL_ID = "budget_alerts";

  private static final String CHANNEL_NAME = "Budget Alerts";

  private static final String CHANNEL_DESCRIPTION = "Notifications about monthly budget usage";

  private static final int NOTIFICATION_ID = 1001;

  private static final int REMINDER_NOTIFICATION_ID = 1002;

  public static void createNotificationChannel(Context context) {

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

      NotificationChannel channel =
          new NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_DEFAULT);

      channel.setDescription(CHANNEL_DESCRIPTION);

      NotificationManager manager = context.getSystemService(NotificationManager.class);

      if (manager != null) {

        manager.createNotificationChannel(channel);
      }
    }
  }

  public static void showBudgetReminder(Context context) {

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {

      return;
    }

    context = androidx.core.content.ContextCompat.getContextForLanguage(context);
    String title = context.getString(R.string.smart_monthly);

    String message = context.getString(R.string.smart_monthly_msg);

    if (com.fincket.app.FincketApp.discreet(context)) {
      title = context.getString(R.string.app_name);
      message = context.getString(R.string.private_message);
    }
    NotificationCompat.Builder builder =
        new NotificationCompat.Builder(context, CHANNEL_ID)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(
                android.app.PendingIntent.getActivity(
                    context,
                    1002,
                    new android.content.Intent(context, com.fincket.app.BudgetActivity.class),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                        | android.app.PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true);

    NotificationManagerCompat.from(context).notify(REMINDER_NOTIFICATION_ID, builder.build());
  }
}
