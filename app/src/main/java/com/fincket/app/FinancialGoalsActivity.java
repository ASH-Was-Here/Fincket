package com.fincket.app;

import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.*;
import androidx.lifecycle.ViewModelProvider;
import com.fincket.app.data.entity.*;
import com.fincket.app.util.*;
import com.fincket.app.viewmodel.FinancialGoalViewModel;
import java.math.BigDecimal;
import java.text.*;
import java.util.*;

public class FinancialGoalsActivity extends ProtectedActivity {
  private FinancialGoalViewModel vm;
  private LinearLayout list;
  private TextView summary;
  private List<FinancialGoal> goals;
  private List<GoalContribution> entries;
  private final int[] categories = {
    R.string.goal_custom,
    R.string.goal_car,
    R.string.goal_home,
    R.string.goal_travel,
    R.string.goal_emergency,
    R.string.goal_purchase
  };
  private final String[] icons = {"◎", "🚗", "⌂", "✈", "🛡", "🛍"};
  private final int[] goalColors = {
    0xFF64748B, 0xFF2563EB, 0xFF0D9488, 0xFFD97706, 0xFF8B5CF6, 0xFFDB2777
  };

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    if (!contentReady) return;
    setContentView(R.layout.activity_goals);
    View root = findViewById(R.id.goalRoot);
    androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
        root,
        (v, insets) -> {
          androidx.core.graphics.Insets i =
              insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
          v.setPadding(i.left, i.top, i.right, i.bottom);
          return insets;
        });
    SmartUi.screen(root);
    list = findViewById(R.id.goalList);
    summary = findViewById(R.id.goalSummary);
    SmartUi.panel(summary, 0);
    SmartUi.text(summary, true);
    findViewById(R.id.goalBack).setOnClickListener(v -> finish());
    findViewById(R.id.goalAdd).setOnClickListener(v -> edit(null));
    vm = new ViewModelProvider(this).get(FinancialGoalViewModel.class);
    vm.goals.observe(
        this,
        x -> {
          goals = x;
          render();
        });
    vm.contributions.observe(
        this,
        x -> {
          entries = x;
          render();
        });
  }

  private String today() {
    return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
  }

  private String money(long n) {
    return com.fincket.app.util.ExchangeRate.money(this, BigDecimal.valueOf(n, 2));
  }

  private long saved(FinancialGoal g) {
    long n = 0;
    for (GoalContribution e : entries) if (e.goalId == g.id) n += e.amount;
    return n;
  }

  private int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  private LinearLayout form() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(android.widget.LinearLayout.VERTICAL);
    l.setPadding(dp(16), dp(8), dp(16), dp(8));
    return l;
  }

  private ScrollView scroll(LinearLayout l) {
    ScrollView s = new ScrollView(this);
    s.addView(l);
    return s;
  }

  private void text(LinearLayout l, String s, int size) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    SmartUi.text(t, size >= 20);
    l.addView(t);
  }

  private void button(LinearLayout l, int label, Runnable r) {
    Button b = SmartUi.cardAction(this, label);
    b.setText(label);
    l.addView(b);
    b.setOnClickListener(v -> r.run());
  }

  private EditText field(LinearLayout l, int label, String initial) {
    text(l, getString(label), 14);
    EditText e = SmartUi.field(this);
    e.setSingleLine(true);
    e.setText(initial);
    if (label == R.string.goal_target || label == R.string.debt_payment_amount) {
      com.fincket.app.util.CurrencyInput ci = new com.fincket.app.util.CurrencyInput(e);
      e.setTag(ci);
      if (!initial.isEmpty()) ci.setBase(new BigDecimal(initial));
    }
    l.addView(e);
    return e;
  }

  private String value(EditText e) {
    return e.getText().toString().trim();
  }

  private Spinner spinner(LinearLayout l, int[] labels, int selected) {
    Spinner s = new Spinner(this);
    String[] a = new String[labels.length];
    for (int i = 0; i < a.length; i++) a[i] = getString(labels[i]);
    s.setAdapter(new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, a));
    l.addView(s);
    s.setSelection(selected);
    return s;
  }

  private EditText date(LinearLayout l, String initial) {
    EditText e = field(l, R.string.goal_date, initial);
    button(
        l,
        R.string.debt_pick_date,
        () -> {
          String d;
          try {
            d = DateKey.normalize(value(e));
          } catch (Exception ex) {
            d = today();
          }
          if (getResources().getConfiguration().getLocales().get(0).getLanguage().equals("fa"))
            PersianDatePicker.show(this, d, e::setText);
          else {
            String[] a = d.split("-");
            new android.app.DatePickerDialog(
                    this,
                    (v, y, m, day) ->
                        e.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, day)),
                    Integer.parseInt(a[0]),
                    Integer.parseInt(a[1]) - 1,
                    Integer.parseInt(a[2]))
                .show();
          }
        });
    return e;
  }

  private long days(String a, String b) {
    try {
      SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
      f.setTimeZone(TimeZone.getTimeZone("UTC"));
      return (f.parse(b).getTime() - f.parse(a).getTime()) / 86400000L;
    } catch (Exception e) {
      return 0;
    }
  }

  private void render() {
    if (goals == null || entries == null) return;
    list.removeAllViews();
    BigDecimal sum = BigDecimal.ZERO;
    int active = 0;
    for (FinancialGoal g : goals) {
      long s = saved(g), left = GoalMath.remaining(g.target, s);
      sum = sum.add(BigDecimal.valueOf(s, 2));
      if (left > 0) active++;
      LinearLayout c = form();
      SmartUi.panel(c, goalColors[Math.max(0, Math.min(goalColors.length - 1, g.color))]);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = dp(12);
      list.addView(c, lp);
      text(c, icons[g.category] + " " + g.title + " · " + getString(categories[g.category]), 20);
      text(c, getString(R.string.goal_amounts, money(s), money(g.target), money(left)), 16);
      int pct = GoalMath.percent(g.target, s);
      ProgressBar bar = SmartUi.meter(this);
      bar.setMax(100);
      bar.setProgress(pct);
      bar.setProgressTintList(
          android.content.res.ColorStateList.valueOf(
              goalColors[Math.max(0, Math.min(goalColors.length - 1, g.color))]));
      SmartUi.add(c, bar);
      text(c, getString(R.string.goal_percent, pct), 14);
      text(
          c,
          getString(
              left == 0
                  ? R.string.goal_complete
                  : !g.dueDate.isEmpty() && g.dueDate.compareTo(today()) < 0
                      ? R.string.goal_late
                      : R.string.goal_active),
          14);
      if (!g.dueDate.isEmpty()) {
        text(c, DisplayDate.format(this, g.dueDate), 14);
        long d = days(today(), g.dueDate);
        if (d > 0 && left > 0)
          text(
              c,
              getString(
                  R.string.goal_required,
                  money(GoalMath.ceil(left, d)),
                  money(GoalMath.ceil(left * 30, d))),
              14);
      }
      String first = today();
      for (GoalContribution e : entries)
        if (e.goalId == g.id && e.date.compareTo(first) < 0) first = e.date;
      long elapsed = days(first, today());
      if (elapsed >= 7 && s > 0 && left > 0) {
        long estimate =
            BigDecimal.valueOf(left)
                .multiply(BigDecimal.valueOf(elapsed))
                .divide(BigDecimal.valueOf(s), 0, java.math.RoundingMode.CEILING)
                .min(BigDecimal.valueOf(365000))
                .longValue();
        text(c, getString(R.string.goal_eta, estimate), 14);
      }
      if (left > 0) button(c, R.string.periodic_saving, () -> savingReminder(g));
      button(c, R.string.goal_deposit, () -> contribute(g, false));
      if (s > 0) button(c, R.string.goal_withdraw, () -> contribute(g, true));
      button(c, R.string.debt_history, () -> history(g));
      button(c, R.string.debt_edit, () -> edit(g));
      button(
          c,
          R.string.debt_delete,
          () ->
              SmartUi.dialog(this)
                  .setMessage(R.string.goal_delete_confirm)
                  .setNegativeButton(android.R.string.cancel, null)
                  .setPositiveButton(
                      android.R.string.ok, (d, w) -> vm.repository.delete(g, this::result))
                  .show());
    }
    summary.setText(
        getString(
            R.string.goal_summary, com.fincket.app.util.ExchangeRate.money(this, sum), active));
    if (goals.isEmpty()) text(list, getString(R.string.goal_empty), 16);
  }

  private void savingReminder(FinancialGoal g) {
    android.content.SharedPreferences p = getSharedPreferences("smart_reminders", MODE_PRIVATE);
    String key = "saving:" + g.id;
    LinearLayout l = form();
    Spinner period =
        spinner(
            l,
            new int[] {
              R.string.reminder_off,
              R.string.reminder_daily,
              R.string.reminder_weekly,
              R.string.reminder_monthly
            },
            p.getInt(key, 0));
    SmartUi.dialog(this)
        .setTitle(R.string.periodic_saving)
        .setView(l)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              int n = period.getSelectedItemPosition();
              if (n != p.getInt(key, 0))
                p.edit().putInt(key, n).putString(key + ":anchor", today()).apply();
              com.fincket.app.notification.SmartReminder.schedule(this);
            })
        .show();
  }

  private void edit(FinancialGoal old) {
    LinearLayout l = form();
    EditText name = field(l, R.string.debt_name, old == null ? "" : old.title),
        amount = field(l, R.string.goal_target, old == null ? "" : DebtMath.plain(old.target));
    text(l, getString(R.string.goal_category), 14);
    Spinner cat = spinner(l, categories, old == null ? 0 : old.category);
    text(l, getString(R.string.goal_priority), 14);
    Spinner priority =
        spinner(
            l,
            new int[] {R.string.goal_low, R.string.goal_normal, R.string.goal_high},
            old == null ? 1 : old.priority);
    text(l, getString(R.string.goal_color), 14);
    Spinner color =
        spinner(
            l,
            new int[] {
              R.string.goal_color_default,
              R.string.goal_color_blue,
              R.string.goal_color_teal,
              R.string.goal_color_orange,
              R.string.goal_color_purple,
              R.string.goal_color_pink
            },
            old == null ? 0 : old.color);
    EditText due = date(l, old == null ? "" : old.dueDate);
    AlertDialog d =
        SmartUi.dialog(this)
            .setTitle(R.string.goal_title)
            .setView(scroll(l))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create();
    d.show();
    d.getButton(-1)
        .setOnClickListener(
            v -> {
              try {
                FinancialGoal g = new FinancialGoal();
                g.id = old == null ? 0 : old.id;
                g.title = value(name);
                g.target = ((com.fincket.app.util.CurrencyInput) amount.getTag()).minor();
                g.category = cat.getSelectedItemPosition();
                g.priority = priority.getSelectedItemPosition();
                g.color = color.getSelectedItemPosition();
                g.dueDate = value(due).isEmpty() ? "" : DateKey.normalize(value(due));
                if (g.title.isEmpty()) throw new IllegalArgumentException();
                d.getButton(-1).setEnabled(false);
                vm.repository.save(g, ok -> done(d, ok));
              } catch (Exception e) {
                result(false);
              }
            });
  }

  private void contribute(FinancialGoal g, boolean withdrawal) {
    LinearLayout l = form();
    EditText amount = field(l, R.string.debt_payment_amount, ""), when = date(l, today());
    AlertDialog d =
        SmartUi.dialog(this)
            .setTitle(withdrawal ? R.string.goal_withdraw : R.string.goal_deposit)
            .setView(scroll(l))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create();
    d.show();
    d.getButton(-1)
        .setOnClickListener(
            v -> {
              try {
                GoalContribution c = new GoalContribution();
                c.goalId = g.id;
                c.amount =
                    ((com.fincket.app.util.CurrencyInput) amount.getTag()).minor()
                        * (withdrawal ? -1 : 1);
                c.date = DateKey.normalize(value(when));
                if (c.date.compareTo(today()) > 0 || !GoalMath.valid(saved(g), c.amount))
                  throw new IllegalArgumentException();
                d.getButton(-1).setEnabled(false);
                vm.repository.contribute(c, ok -> done(d, ok));
              } catch (Exception e) {
                result(false);
              }
            });
  }

  private void history(FinancialGoal g) {
    LinearLayout l = form();
    boolean any = false;
    for (GoalContribution c : entries)
      if (c.goalId == g.id) {
        any = true;
        LinearLayout row = form();
        SmartUi.panel(row, 0);
        text(row, getString(c.amount < 0 ? R.string.goal_withdraw : R.string.goal_deposit), 14);
        text(row, DisplayDate.format(this, c.date) + " · " + money(c.amount), 16);
        SmartUi.add(l, row);
      }
    if (!any) text(l, getString(R.string.goal_empty), 14);
    SmartUi.dialog(this)
        .setTitle(R.string.debt_history)
        .setView(scroll(l))
        .setPositiveButton(android.R.string.ok, null)
        .show();
  }

  private void done(AlertDialog d, boolean ok) {
    if (isFinishing() || isDestroyed()) return;
    if (ok) d.dismiss();
    else {
      d.getButton(-1).setEnabled(true);
      result(false);
    }
  }

  private void result(boolean ok) {
    if (!ok && !isFinishing() && !isDestroyed())
      Toast.makeText(this, R.string.debt_invalid, Toast.LENGTH_LONG).show();
  }
}
