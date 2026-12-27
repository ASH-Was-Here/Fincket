package com.fincket.app.notification;

import com.fincket.app.SmartUi;
import android.app.*;
import android.content.*;
import android.os.Build;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.NotificationCompat;
import com.fincket.app.*;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.*;
import com.fincket.app.util.BudgetPeriod;
import com.fincket.app.util.BudgetPolicy;
import com.fincket.app.util.DisplayDate;
import com.fincket.app.util.ExchangeRate;
import com.fincket.app.util.ReminderAdvice;
import com.fincket.app.util.Settlement;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;

public final class SmartReminder extends BroadcastReceiver {
  private static final String CHANNEL = "smart_finance";
  private static final int[] LABELS = {
    R.string.smart_debt,
    R.string.smart_receivable,
    R.string.smart_overdue,
    R.string.smart_80,
    R.string.smart_100,
    R.string.smart_pace,
    R.string.smart_goal
  };

  private static SharedPreferences prefs(Context c) {
    return c.getSharedPreferences("smart_reminders", Context.MODE_PRIVATE);
  }

  private static boolean enabled(SharedPreferences p, int i) {
    return p.getBoolean("enabled" + i, true);
  }

  public static void schedule(Context c) {
    SharedPreferences p = prefs(c);
    Calendar next = Calendar.getInstance();
    next.set(Calendar.HOUR_OF_DAY, p.getInt("hour", 21));
    next.set(Calendar.MINUTE, p.getInt("minute", 0));
    next.set(Calendar.SECOND, 0);
    next.set(Calendar.MILLISECOND, 0);
    if (next.getTimeInMillis() <= System.currentTimeMillis()) next.add(Calendar.DATE, 1);
    AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
    if (a == null) return;
    PendingIntent pi =
        PendingIntent.getBroadcast(
            c,
            7301,
            new Intent(c, SmartReminder.class),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
  }

  public static void settings(AppCompatActivity c) {
    SharedPreferences p = prefs(c);
    LinearLayout l = new LinearLayout(c);
    l.setOrientation(android.widget.LinearLayout.VERTICAL);
    l.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
    l.setDividerDrawable(androidx.appcompat.content.res.AppCompatResources.getDrawable(c, R.drawable.glass_divider));
    l.setPadding(dp(c, 20), dp(c, 12), dp(c, 20), dp(c, 12));
    CheckBox[] checks = new CheckBox[LABELS.length];
    for (int i = 0; i < checks.length; i++) {
      if (i == 0 || i == 3 || i == 6)
        heading(
            l,
            i == 0
                ? R.string.polish_debt
                : i == 3 ? R.string.polish_budget : R.string.polish_goals);
      checks[i] = new CheckBox(c);
      checks[i].setBackgroundResource(R.drawable.glass_row);
      checks[i].setText(LABELS[i]);
      checks[i].setMinHeight(dp(c, 48));
      checks[i].setChecked(enabled(p, i));
      l.addView(checks[i]);
    }
    heading(l, R.string.polish_schedule);
    TextView label = new TextView(c);
    label.setText(R.string.smart_days);
    l.addView(label);
    NumberPicker days = new NumberPicker(c);
    days.setMinValue(0);
    days.setMaxValue(7);
    days.setValue(p.getInt("days", 3));
    l.addView(days);
    com.google.android.material.button.MaterialButton time =
        new com.google.android.material.button.MaterialButton(c);
    int[] hm = {p.getInt("hour", 21), p.getInt("minute", 0)};
    Runnable refresh =
        () ->
            time.setText(c.getString(R.string.reminder_time_line, c.getString(R.string.smart_hour),
                String.format(Locale.US, "%02d:%02d", hm[0], hm[1])));
    refresh.run();
    l.addView(time);
    time.setOnClickListener(
        v ->
            new TimePickerDialog(
                    c,
                    (w, h, m) -> {
                      hm[0] = h;
                      hm[1] = m;
                      refresh.run();
                    },
                    hm[0],
                    hm[1],
                    true)
                .show());
    ScrollView scroll = new ScrollView(c);
    scroll.addView(l);
    SmartUi.dialog(c)
        .setTitle(R.string.smart_settings)
        .setView(scroll)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              SharedPreferences.Editor e = p.edit();
              for (int i = 0; i < checks.length; i++)
                e.putBoolean("enabled" + i, checks[i].isChecked());
              e.putInt("days", days.getValue())
                  .putInt("hour", hm[0])
                  .putInt("minute", hm[1])
                  .apply();
              schedule(c);
              Toast.makeText(c, R.string.smart_saved, Toast.LENGTH_SHORT).show();
            })
        .show();
  }

  private static int dp(Context c, int n) {
    return Math.round(n * c.getResources().getDisplayMetrics().density);
  }

  private static void heading(LinearLayout l, int res) {
    Context c = l.getContext();
    TextView t = new TextView(c);
    t.setText(res);
    t.setTextSize(16);
    t.setTypeface(null, android.graphics.Typeface.BOLD);
    t.setTextColor(c.getColor(R.color.smart_text));
    t.setPadding(0, dp(c, 12), 0, dp(c, 4));
    l.addView(t);
  }

  /**
   * Re-evaluates budget thresholds immediately after a transaction mutation. Call from a background
   * executor because this method performs Room queries.
   */
  public static void checkNow(Context context) {
    Context app = context.getApplicationContext();
    try {
      check(app);
    } catch (Exception e) {
      android.util.Log.e("SmartReminder", "Immediate notification check failed");
    }
  }

  @Override
  public void onReceive(Context c, Intent intent) {
    Context app = c.getApplicationContext();
    schedule(app);
    PendingResult pending = goAsync();
    com.fincket.app.FincketApp.WRITES.execute(
        () -> {
          try {
            check(app);
          } catch (Exception e) {
            android.util.Log.e("SmartReminder", "Check failed");
          } finally {
            pending.finish();
          }
        });
  }

  private static String date(Calendar c) {
    return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
  }

  private static void check(Context app) {
    synchronized (com.fincket.app.util.LocalBackup.class) {
      checkLocked(app);
    }
  }

  private static void checkLocked(Context app) {
    Context c = androidx.core.content.ContextCompat.getContextForLanguage(app);
    SharedPreferences p = prefs(app);
    AppDatabase db = AppDatabase.getInstance(app);
    Calendar now = Calendar.getInstance(Locale.US);
    String today = date(now);
    Calendar end = (Calendar) now.clone();
    end.add(Calendar.DATE, p.getInt("days", 3));
    String horizon = date(end);
    List<Debt> active = db.debtDao().activeForReminders();
    for (Debt d : active) {
      if (d.dueDate.isEmpty()) continue;
      boolean late = d.dueDate.compareTo(today) < 0;
      int type = "RECEIVABLE".equals(d.kind) ? 1 : late ? 2 : 0;
      if (enabled(p, type) && (late || d.dueDate.compareTo(horizon) <= 0))
        send(
            c,
            p,
            "debt:" + d.id + ":" + d.dueDate + ":" + type,
            LABELS[type],
            c.getString(R.string.smart_due_msg, d.title, DisplayDate.format(c, d.dueDate)),
            DebtActivity.class);
    }
    if (enabled(p, 6))
      for (FinancialGoal g : db.goalDao().activeForReminders())
        if (g.dueDate.compareTo(horizon) <= 0)
          send(
              c,
              p,
              "goal:" + g.id + ":" + g.dueDate,
              R.string.smart_goal,
              c.getString(R.string.smart_due_msg, g.title, DisplayDate.format(c, g.dueDate)),
              FinancialGoalsActivity.class);
    List<Settlement.Item> items = new ArrayList<>();
    List<Long> ids = new ArrayList<>();
    Settlement.Result advice = null;
    SharedPreferences plan = app.getSharedPreferences("settlement_plan", Context.MODE_PRIVATE);
    int method = plan.getInt("method", 0);
    try {
      if (method == 1 || method == 2) {
        for (Debt d : active)
          if (!"RECEIVABLE".equals(d.kind)) {
            long left = Math.max(0, d.total - db.debtDao().paid(d.id));
            if (left > 0) {
              items.add(
                  new Settlement.Item(
                      d.title, left, d.installment, BigDecimal.valueOf(d.annualRate)));
              ids.add(d.id);
            }
          }
        long budget =
            new BigDecimal(plan.getString("budget", "0")).movePointRight(2).longValueExact();
        if (budget > 0)
          advice = ReminderAdvice.plan(items, budget, method, plan.getBoolean("accrue", false));
      }
    } catch (RuntimeException e) {
      android.util.Log.w("SmartReminder", "Plan unavailable");
    }
    for (Debt d : active) {
      String due = p.getString("installment:" + d.id, "");
      if ("RECEIVABLE".equals(d.kind) || due.isEmpty() || due.compareTo(horizon) > 0) continue;
      long left = Math.max(0, d.total - db.debtDao().paid(d.id));
      long amount = Math.min(left, d.installment);
      String msg = c.getString(R.string.smart_due_msg, d.title, DisplayDate.format(c, due));
      if (amount > 0)
        msg += " · " + com.fincket.app.util.ExchangeRate.money(c, BigDecimal.valueOf(amount, 2));
      int index = ids.indexOf(d.id);
      if (advice != null && index >= 0) {
        if (advice.shortfall) msg += " · " + c.getString(R.string.advice_shortfall);
        else if (index < advice.firstPayments.size()) {
          msg +=
              " · "
                  + c.getString(
                      R.string.advice_payment,
                      method == 1 ? "Snowball" : "Avalanche",
                      ExchangeRate.money(c, advice.firstPayments.get(index).movePointLeft(2)));
          if (index == advice.firstPriority) msg += " · " + c.getString(R.string.advice_priority);
        }
      }
      send(
          c,
          p,
          "installment:" + d.id + ":" + due + ":" + (due.compareTo(today) < 0 ? "late" : "due"),
          R.string.installment_reminder,
          msg,
          DebtActivity.class);
    }
    for (FinancialGoal g : db.goalDao().activeForSaving()) {
      String key = "saving:" + g.id;
      int period = p.getInt(key, 0);
      String anchor = p.getString(key + ":anchor", today);
      String occurrence = com.fincket.app.util.ReminderPeriod.occurrence(anchor, today, period);
      if (occurrence == null) continue;
      long left = Math.max(0, g.target - db.goalDao().saved(g.id));
      String msg =
          c.getString(
              R.string.saving_remaining,
              g.title,
              com.fincket.app.util.ExchangeRate.money(c, BigDecimal.valueOf(left, 2)));
      long suggested = ReminderAdvice.saving(left, today, g.dueDate, period);
      if (suggested > 0)
        msg +=
            " · "
                + c.getString(
                    R.string.advice_saving,
                    ExchangeRate.money(c, BigDecimal.valueOf(suggested, 2)));
      send(
          c,
          p,
          key + ":" + occurrence,
          R.string.periodic_saving,
          msg,
          FinancialGoalsActivity.class);
    }
    BudgetPolicy.Active activeBudget = BudgetPolicy.today(db.budgetDao().snapshot());
    Budget b = activeBudget.budget;
    if (b == null || b.getAmount() <= 0) return;
    BudgetPeriod bp = activeBudget.period;
    String month = bp.key();
    BigDecimal sum =
        com.fincket.app.util.FinanceMath.total(
            db.transactionDao().getPeriodExpenseAmounts(bp.start, bp.end));
    double spent = sum.doubleValue(), limit = b.getAmount();
    int threshold =
        com.fincket.app.util.FinanceMath.threshold(sum, BigDecimal.valueOf(b.getAmountMinor(), 2));
    int type = threshold == 100 ? 4 : threshold == 80 ? 3 : -1;

    if (type >= 0 && enabled(p, type))
      send(
          c,
          p,
          "budget:" + month + ":" + type,
          LABELS[type],
          c.getString(
              R.string.smart_budget_msg,
              com.fincket.app.util.ExchangeRate.money(c, sum),
              com.fincket.app.util.ExchangeRate.money(c, limit)),
          BudgetActivity.class);
    if (spent < limit && spent > 0 && spent / bp.day * bp.days > limit && enabled(p, 5))
      send(
          c,
          p,
          "budget:" + month + ":5",
          LABELS[5],
          c.getString(R.string.smart_pace_msg),
          BudgetActivity.class);
  }

  private static void send(
      Context c, SharedPreferences p, String key, int title, String msg, Class<?> target) {
    if (p.getBoolean("sent:" + key, false)) return;
    NotificationManager nm = c.getSystemService(NotificationManager.class);
    if (nm == null || !nm.areNotificationsEnabled()) return;
    if (Build.VERSION.SDK_INT >= 33
        && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
            != android.content.pm.PackageManager.PERMISSION_GRANTED) return;
    if (Build.VERSION.SDK_INT >= 26) {
      nm.createNotificationChannel(
          new NotificationChannel(
              CHANNEL,
              c.getString(R.string.smart_settings),
              NotificationManager.IMPORTANCE_DEFAULT));
      if (nm.getNotificationChannel(CHANNEL).getImportance() == NotificationManager.IMPORTANCE_NONE)
        return;
    }
    PendingIntent pi =
        PendingIntent.getActivity(
            c,
            target == DebtActivity.class
                ? 7302
                : target == FinancialGoalsActivity.class ? 7305 : 7303,
            new Intent(c, target),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    boolean hide = com.fincket.app.FincketApp.discreet(c);
    if (hide) msg = c.getString(R.string.private_message);
    nm.notify(
        key,
        7304,
        new NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentTitle(c.getString(hide ? R.string.app_name : title))
            .setContentText(msg)
            .setStyle(new NotificationCompat.BigTextStyle().bigText(msg))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build());
    p.edit().putBoolean("sent:" + key, true).apply();
  }
}
