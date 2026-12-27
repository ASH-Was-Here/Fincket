package com.fincket.app;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.lifecycle.ViewModelProvider;
import com.fincket.app.data.entity.*;
import com.fincket.app.util.*;
import com.fincket.app.viewmodel.DebtViewModel;
import java.math.BigDecimal;
import java.text.SimpleDateFormat;
import java.util.*;

public class DebtActivity extends ProtectedActivity {
  private DebtViewModel vm;
  private LinearLayout list;
  private TextView summary;
  private List<Debt> debts = Collections.emptyList();
  private List<DebtPayment> payments = Collections.emptyList();
  private boolean loadedDebts, loadedPayments;

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    if (!contentReady) return;
    setContentView(R.layout.activity_debt);
    View root = findViewById(R.id.debtRoot);
    androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(
        root,
        (v, insets) -> {
          androidx.core.graphics.Insets i =
              insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
          v.setPadding(i.left, i.top, i.right, i.bottom);
          return insets;
        });
    list = findViewById(R.id.debtList);
    summary = findViewById(R.id.debtSummary);
    findViewById(R.id.debtBack).setOnClickListener(v -> finish());
    findViewById(R.id.debtAdd).setOnClickListener(v -> edit(null));
    vm = new ViewModelProvider(this).get(DebtViewModel.class);
    vm.debts.observe(
        this,
        x -> {
          debts = x;
          loadedDebts = true;
          render();
        });
    vm.payments.observe(
        this,
        x -> {
          payments = x;
          loadedPayments = true;
          render();
        });
  }

  private String today() {
    return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
  }

  private long paid(Debt d) {
    long n = 0;
    for (DebtPayment p : payments) if (p.debtId == d.id) n += p.amount;
    return n;
  }

  private String money(long n) {
    return com.fincket.app.util.ExchangeRate.money(this, BigDecimal.valueOf(n, 2));
  }

  private int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  private TextView text(LinearLayout box, String s, int size) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(getColor(R.color.text_primary));
    t.setPadding(0, dp(3), 0, dp(3));
    box.addView(t);
    return t;
  }

  private void button(LinearLayout box, int label, Runnable action) {
    Button b = SmartUi.cardAction(this, label);
    b.setText(label);
    box.addView(b);
    b.setOnClickListener(v -> action.run());
  }

  private String kind(Debt d) {
    return getString(
        d.kind.equals("LOAN")
            ? R.string.debt_loan
            : d.kind.equals("RECEIVABLE") ? R.string.debt_receivable : R.string.debt_payable);
  }

  private void render() {
    if (!loadedDebts || !loadedPayments) return;
    list.removeAllViews();
    BigDecimal owe = BigDecimal.ZERO, receive = BigDecimal.ZERO;
    button(list, R.string.settlement_title, this::settlement);
    for (Debt d : debts) {
      long p = paid(d), left = DebtMath.remaining(d.total, p);
      if (d.kind.equals("RECEIVABLE")) receive = receive.add(BigDecimal.valueOf(left, 2));
      else owe = owe.add(BigDecimal.valueOf(left, 2));
      LinearLayout card = new LinearLayout(this);
      card.setOrientation(android.widget.LinearLayout.VERTICAL);
      card.setPadding(dp(16), dp(12), dp(16), dp(12));
      card.setBackgroundResource(R.drawable.finance_panel);
      card.setElevation(dp(2));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
      lp.bottomMargin = dp(12);
      list.addView(card, lp);
      text(card, d.title + " · " + kind(d), 20).setTypeface(null, android.graphics.Typeface.BOLD);
      text(card, d.party, 14);
      text(card, getString(R.string.debt_amounts, money(d.total), money(p), money(left)), 16);
      int status =
          left == 0
              ? R.string.debt_settled
              : d.dueDate.compareTo(today()) < 0 ? R.string.debt_overdue : R.string.debt_active;
      text(card, getString(status) + " · " + DisplayDate.format(this, d.dueDate), 14);
      if (d.installment > 0)
        text(
            card,
            getString(R.string.debt_installment_info, money(d.installment), d.installments),
            14);
      if (d.annualRate > 0) text(card, getString(R.string.debt_rate_info, d.annualRate), 14);
      if (left > 0 && (d.installment > 0 || d.installments > 0))
        button(card, R.string.debt_schedule, () -> showSchedule(d, left));
      if (left > 0 && !d.kind.equals("RECEIVABLE"))
        button(card, R.string.installment_reminder, () -> installmentReminder(d));
      if (!d.note.isEmpty()) text(card, d.note, 14);
      ProgressBar bar = SmartUi.meter(this);
      bar.setMax(100);
      bar.setProgress(DebtMath.percent(d.total, p));
      card.addView(bar);
      text(card, getString(R.string.debt_percent, DebtMath.percent(d.total, p)), 14);
      if (left > 0) button(card, R.string.debt_pay, () -> pay(d));
      button(card, R.string.debt_history, () -> history(d));
      button(card, R.string.debt_edit, () -> edit(d));
      button(
          card,
          R.string.debt_delete,
          () -> confirm(R.string.debt_delete_confirm, () -> vm.repository.delete(d, this::result)));
    }
    java.text.NumberFormat fmt =
        java.text.NumberFormat.getNumberInstance(
            getResources().getConfiguration().getLocales().get(0));
    summary.setText(
        getString(
            R.string.debt_summary,
            com.fincket.app.util.ExchangeRate.money(this, owe),
            com.fincket.app.util.ExchangeRate.money(this, receive)));
    if (debts.isEmpty()) text(list, getString(R.string.debt_empty), 16);
  }

  private void installmentReminder(Debt debt) {
    android.content.SharedPreferences p = getSharedPreferences("smart_reminders", MODE_PRIVATE);
    String key = "installment:" + debt.id;
    LinearLayout l = form();
    EditText due = date(l, p.getString(key, debt.dueDate));
    AlertDialog dialog =
        SmartUi.dialog(this)
            .setTitle(R.string.installment_reminder)
            .setView(scroll(l))
            .setNeutralButton(R.string.reminder_off, (d, w) -> p.edit().remove(key).apply())
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create();
    dialog.show();
    dialog
        .getButton(-1)
        .setOnClickListener(
            v -> {
              try {
                String date = DateKey.normalize(value(due));
                p.edit().putString(key, date).apply();
                com.fincket.app.notification.SmartReminder.schedule(this);
                dialog.dismiss();
              } catch (Exception e) {
                invalid();
              }
            });
  }

  private void showSchedule(Debt debt, long remaining) {
    try {
      InstallmentPlanner.Result plan =
          InstallmentPlanner.build(
              remaining, debt.installment, debt.installments, debt.annualRate, debt.dueDate);
      LinearLayout content = form();
      text(
          content,
          getString(R.string.debt_schedule_summary, plan.rows.size(), money(plan.totalInterest)),
          16);
      if (plan.insufficientPayment)
        text(content, getString(R.string.debt_schedule_insufficient), 14);
      for (InstallmentPlanner.Row row : plan.rows) {
        text(
            content,
            getString(
                R.string.debt_schedule_row,
                row.number,
                DisplayDate.format(this, row.date),
                money(row.payment),
                money(row.principal),
                money(row.interest),
                money(row.closingBalance)),
            14);
      }
      SmartUi.dialog(this)
          .setTitle(R.string.debt_schedule)
          .setView(scroll(content))
          .setPositiveButton(android.R.string.ok, null)
          .show();
    } catch (Exception ex) {
      invalid();
    }
  }

  private void settlement() {
    List<Settlement.Item> items = new ArrayList<>();
    for (Debt d : debts) {
      long left = DebtMath.remaining(d.total, paid(d));
      if (!d.kind.equals("RECEIVABLE") && left > 0)
        items.add(
            new Settlement.Item(d.title, left, d.installment, BigDecimal.valueOf(d.annualRate)));
    }
    LinearLayout l = form();
    if (items.isEmpty()) {
      text(l, getString(R.string.settlement_empty), 16);
      SmartUi.dialog(this)
          .setTitle(R.string.settlement_title)
          .setView(l)
          .setPositiveButton(android.R.string.ok, null)
          .show();
      return;
    }
    android.content.SharedPreferences prefs = getSharedPreferences("settlement_plan", MODE_PRIVATE);
    Spinner method = new Spinner(this);
    method.setAdapter(
        new ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            new String[] {getString(R.string.plan_compare), "Snowball", "Avalanche"}));
    l.addView(method);
    method.setSelection(Math.max(0, Math.min(2, prefs.getInt("method", 0))));
    EditText budget = field(l, R.string.settlement_budget, prefs.getString("budget", ""), true);
    CheckBox accrue = new CheckBox(this);
    accrue.setText(R.string.settlement_accrue);
    accrue.setChecked(prefs.getBoolean("accrue", false));
    l.addView(accrue);
    text(l, getString(R.string.settlement_note), 14);
    LinearLayout output = new LinearLayout(this);
    output.setOrientation(android.widget.LinearLayout.VERTICAL);
    Runnable calculate =
        () -> {
          output.removeAllViews();
          try {
            long amount = ((com.fincket.app.util.CurrencyInput) budget.getTag()).minor();
            int choice = method.getSelectedItemPosition();
            boolean interest = accrue.isChecked();
            Settlement.Result snow = Settlement.run(items, amount, false, interest),
                ava = Settlement.run(items, amount, true, interest);
            if (choice == 0) {
              if (snow.complete && ava.complete) {
                text(
                    output,
                    getString(
                        R.string.plan_difference,
                        formatMinor(snow.interest.subtract(ava.interest).abs()),
                        Math.abs(snow.months - ava.months)),
                    14);
                text(
                    output,
                    getString(
                        R.string.plan_recommend,
                        snow.interest.compareTo(ava.interest) < 0
                            ? "Snowball"
                            : snow.interest.compareTo(ava.interest) > 0
                                ? "Avalanche"
                                : snow.months < ava.months
                                    ? "Snowball"
                                    : ava.months < snow.months
                                        ? "Avalanche"
                                        : getString(R.string.plan_tie)),
                    14);
              } else if (snow.complete || ava.complete)
                text(
                    output,
                    getString(R.string.plan_recommend, snow.complete ? "Snowball" : "Avalanche"),
                    14);
            }
            if (choice != 2) showSettlement(output, items, snow, false);
            if (choice != 1) showSettlement(output, items, ava, true);
          } catch (Exception e) {
            invalid();
          }
        };
    button(l, R.string.settlement_run, calculate);
    button(
        l,
        R.string.plan_save,
        () -> {
          try {
            long amount = ((com.fincket.app.util.CurrencyInput) budget.getTag()).minor();
            prefs
                .edit()
                .putInt("method", method.getSelectedItemPosition())
                .putString("budget", DebtMath.plain(amount))
                .putBoolean("accrue", accrue.isChecked())
                .apply();
            calculate.run();
            Toast.makeText(this, R.string.plan_saved, Toast.LENGTH_SHORT).show();
          } catch (Exception e) {
            invalid();
          }
        });
    l.addView(output);
    SmartUi.dialog(this)
        .setTitle(R.string.settlement_title)
        .setView(scroll(l))
        .setPositiveButton(android.R.string.ok, null)
        .show();
    if (!value(budget).isEmpty()) calculate.run();
  }

  private void showSettlement(
      LinearLayout output, List<Settlement.Item> items, Settlement.Result r, boolean avalanche) {
    text(output, avalanche ? "Avalanche" : "Snowball", 20);
    text(
        output,
        getResources().getQuantityString(
            r.shortfall
                ? R.plurals.settlement_shortfall
                : r.complete ? R.plurals.settlement_complete : R.plurals.settlement_limit,
            r.months,
            r.months),
        16);
    text(output, getString(R.string.settlement_interest, formatMinor(r.interest)), 14);
    if (!r.firstPayments.isEmpty()) {
      text(output, getString(R.string.plan_first), 16);
      if (r.firstPriority >= 0)
        text(output, getString(R.string.plan_priority, items.get(r.firstPriority).name), 14);
      for (int i = 0; i < items.size(); i++)
        text(output, items.get(i).name + " : " + formatMinor(r.firstPayments.get(i)), 14);
    }
    if (!r.order.isEmpty()) text(output, android.text.TextUtils.join(" → ", r.order), 14);
    BigDecimal initial = r.balances.get(0);
    for (int i = 0; i < r.balances.size(); i++) {
      if (i != 0 && i != r.months && r.months > 24 && i % ((r.months + 23) / 24) != 0) continue;
      BigDecimal balance = r.balances.get(i);
      text(output, getString(R.string.settlement_month, i, formatMinor(balance)), 12);
      ProgressBar bar = SmartUi.meter(this);
      bar.setMax(100);
      bar.setProgress(
          initial.signum() == 0
              ? 0
              : balance
                  .multiply(BigDecimal.valueOf(100))
                  .divide(initial, 0, java.math.RoundingMode.HALF_UP)
                  .min(BigDecimal.valueOf(100))
                  .intValue());
      output.addView(bar);
    }
  }

  private String formatMinor(BigDecimal n) {
    return com.fincket.app.util.ExchangeRate.money(this, n.movePointLeft(2));
  }

  private LinearLayout form() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(android.widget.LinearLayout.VERTICAL);
    l.setPadding(dp(20), dp(8), dp(20), dp(8));
    return l;
  }

  private ScrollView scroll(LinearLayout l) {
    ScrollView s = new ScrollView(this);
    s.addView(l);
    return s;
  }

  private EditText field(LinearLayout l, int label, String value, boolean numeric) {
    text(l, getString(label), 14);
    EditText e = SmartUi.field(this);
    e.setSingleLine(true);
    e.setInputType(
        numeric
            ? InputType.TYPE_CLASS_TEXT
            : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
    e.setText(value);
    if (label == R.string.settlement_budget
        || label == R.string.debt_total
        || label == R.string.debt_installment
        || label == R.string.debt_payment_amount) {
      com.fincket.app.util.CurrencyInput ci = new com.fincket.app.util.CurrencyInput(e);
      e.setTag(ci);
      if (!value.isEmpty()) ci.setBase(new BigDecimal(value));
    }
    l.addView(e);
    return e;
  }

  private String value(EditText e) {
    return e.getText().toString().trim();
  }

  private EditText date(LinearLayout l, String iso) {
    EditText e = field(l, R.string.debt_date, iso, false);
    button(
        l,
        R.string.debt_pick_date,
        () -> {
          String initial;
          try {
            initial = DateKey.normalize(value(e));
          } catch (Exception ex) {
            initial = today();
          }
          if (getResources().getConfiguration().getLocales().get(0).getLanguage().equals("fa"))
            PersianDatePicker.show(this, initial, e::setText);
          else {
            String[] a = initial.split("-");
            new android.app.DatePickerDialog(
                    this,
                    (v, y, m, d) ->
                        e.setText(String.format(Locale.US, "%04d-%02d-%02d", y, m + 1, d)),
                    Integer.parseInt(a[0]),
                    Integer.parseInt(a[1]) - 1,
                    Integer.parseInt(a[2]))
                .show();
          }
        });
    return e;
  }

  private void edit(Debt old) {
    LinearLayout l = form();
    EditText title = field(l, R.string.debt_name, old == null ? "" : old.title, false),
        party = field(l, R.string.debt_party, old == null ? "" : old.party, false);
    Spinner type = new Spinner(this);
    type.setAdapter(
        new ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            new String[] {
              getString(R.string.debt_payable),
              getString(R.string.debt_receivable),
              getString(R.string.debt_loan)
            }));
    l.addView(type);
    if (old != null)
      type.setSelection(old.kind.equals("LOAN") ? 2 : old.kind.equals("RECEIVABLE") ? 1 : 0);
    EditText
        total = field(l, R.string.debt_total, old == null ? "" : DebtMath.plain(old.total), true),
        due = date(l, old == null ? today() : old.dueDate),
        installment =
            field(
                l,
                R.string.debt_installment,
                old == null || old.installment == 0 ? "" : DebtMath.plain(old.installment),
                true),
        count =
            field(
                l,
                R.string.debt_count,
                old == null || old.installments == 0 ? "" : String.valueOf(old.installments),
                true),
        rate =
            field(
                l,
                R.string.debt_rate,
                old == null || old.annualRate == 0 ? "" : String.valueOf(old.annualRate),
                true),
        note = field(l, R.string.debt_note, old == null ? "" : old.note, false);
    AlertDialog dialog =
        SmartUi.dialog(this)
            .setTitle(old == null ? R.string.debt_add : R.string.debt_edit)
            .setView(scroll(l))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create();
    dialog.show();
    dialog
        .getButton(-1)
        .setOnClickListener(
            v -> {
              try {
                Debt d = new Debt();
                d.id = old == null ? 0 : old.id;
                d.title = value(title);
                d.party = value(party);
                d.kind =
                    new String[] {"DEBT", "RECEIVABLE", "LOAN"}[type.getSelectedItemPosition()];
                d.total = ((com.fincket.app.util.CurrencyInput) total.getTag()).minor();
                d.dueDate = DateKey.normalize(value(due));
                d.installment =
                    value(installment).isEmpty()
                        ? 0
                        : ((com.fincket.app.util.CurrencyInput) installment.getTag()).minor();
                d.installments = value(count).isEmpty() ? 0 : Integer.parseInt(value(count));
                d.annualRate = value(rate).isEmpty() ? 0 : AmountParser.parse(value(rate));
                d.note = value(note);
                if (d.title.isEmpty()
                    || d.installments < 0
                    || d.installments > 1200
                    || d.annualRate > 1000
                    || d.installment > d.total) throw new IllegalArgumentException();
                submit(dialog, cb -> vm.repository.save(d, cb));
              } catch (Exception ex) {
                invalid();
              }
            });
  }

  private interface Submit {
    void run(com.fincket.app.data.repository.DebtRepository.Result cb);
  }

  private void submit(AlertDialog dialog, Submit action) {
    dialog.getButton(-1).setEnabled(false);
    action.run(
        ok -> {
          if (isFinishing() || isDestroyed()) return;
          if (ok) dialog.dismiss();
          else {
            dialog.getButton(-1).setEnabled(true);
            invalid();
          }
        });
  }

  private void pay(Debt d) {
    LinearLayout l = form();
    text(
        l,
        getString(
            R.string.debt_amounts,
            money(d.total),
            money(paid(d)),
            money(DebtMath.remaining(d.total, paid(d)))),
        14);
    EditText amount = field(l, R.string.debt_payment_amount, "", true), date = date(l, today());
    AlertDialog dialog =
        SmartUi.dialog(this)
            .setTitle(R.string.debt_pay)
            .setView(scroll(l))
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(android.R.string.ok, null)
            .create();
    dialog.show();
    dialog
        .getButton(-1)
        .setOnClickListener(
            v -> {
              try {
                DebtPayment p = new DebtPayment();
                p.debtId = d.id;
                p.amount = ((com.fincket.app.util.CurrencyInput) amount.getTag()).minor();
                p.date = DateKey.normalize(value(date));
                if (p.date.compareTo(today()) > 0 || !DebtMath.canPay(d.total, paid(d), p.amount))
                  throw new IllegalArgumentException();
                submit(dialog, cb -> vm.repository.pay(p, cb));
              } catch (Exception e) {
                invalid();
              }
            });
  }

  private void history(Debt d) {
    LinearLayout l = form();
    AlertDialog dialog =
        SmartUi.dialog(this)
            .setTitle(R.string.debt_history)
            .setView(scroll(l))
            .setPositiveButton(android.R.string.ok, null)
            .create();
    boolean any = false;
    for (DebtPayment p : payments)
      if (p.debtId == d.id) {
        any = true;
        text(l, DisplayDate.format(this, p.date) + " · " + money(p.amount), 16);
        button(
            l,
            R.string.debt_delete,
            () ->
                confirm(
                    R.string.debt_payment_delete,
                    () ->
                        vm.repository.deletePayment(
                            p,
                            ok -> {
                              result(ok);
                              if (ok) dialog.dismiss();
                            })));
      }
    if (!any) text(l, getString(R.string.debt_empty_payments), 16);
    dialog.show();
  }

  private void confirm(int message, Runnable action) {
    SmartUi.dialog(this)
        .setMessage(message)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(android.R.string.ok, (d, w) -> action.run())
        .show();
  }

  private void result(boolean ok) {
    if (!ok && !isFinishing() && !isDestroyed()) invalid();
  }

  private void invalid() {
    Toast.makeText(this, R.string.debt_invalid, Toast.LENGTH_LONG).show();
  }
}
