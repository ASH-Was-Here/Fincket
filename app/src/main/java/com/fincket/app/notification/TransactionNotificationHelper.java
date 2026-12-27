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

public class TransactionNotificationHelper {

  private static final String CHANNEL_ID = "transaction_reminders";

  private static final String CHANNEL_NAME = "Transaction Reminders";

  private static final String CHANNEL_DESCRIPTION = "Reminders to record daily transactions";

  private static final int NOTIFICATION_ID = 2002;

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

  public static void showTransactionReminder(Context context) {

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED) {

      return;
    }

    context = androidx.core.content.ContextCompat.getContextForLanguage(context);
    String title = context.getString(R.string.smart_transaction);

    String message = context.getString(R.string.smart_transaction_msg);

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
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(
                android.app.PendingIntent.getActivity(
                    context,
                    2002,
                    new android.content.Intent(
                        context, com.fincket.app.AddTransactionActivity.class),
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT
                        | android.app.PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true);

    NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
  }
}
