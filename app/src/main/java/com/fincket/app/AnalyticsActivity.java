package com.fincket.app;

import android.os.Bundle;
import android.widget.*;
import com.fincket.app.data.database.AppDatabase;
import com.fincket.app.data.entity.*;
import com.fincket.app.util.Analytics;
import com.fincket.app.util.BudgetPolicy;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.data.*;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import java.math.*;
import java.text.*;
import java.util.*;
import java.util.concurrent.*;

public class AnalyticsActivity extends ProtectedActivity {
  private final ExecutorService worker = Executors.newSingleThreadExecutor();
  private List<Transaction> transactions;
  private List<Category> categories;
  private int generation;
  private LinearLayout panel;
  private boolean fa;

  private String tr(String en, String f) {
    return fa ? f : en;
  }

  private String money(BigDecimal a) {
    return com.fincket.app.util.ExchangeRate.money(this, a);
  }

  @Override
  public void onCreate(Bundle b) {
    super.onCreate(b);
    if (!contentReady) return;
    fa = "fa".equals(getResources().getConfiguration().getLocales().get(0).getLanguage());
    setTitle(R.string.analytics_title);
    ScrollView scroll = new ScrollView(this);
    panel = new LinearLayout(this);
    panel.setOrientation(LinearLayout.VERTICAL);
    int pad = (int) (16 * getResources().getDisplayMetrics().density);
    panel.setPadding(pad, pad, pad, pad);
    scroll.addView(panel);
    SmartUi.screen(scroll);
    SmartUi.insets(scroll);
    setContentView(scroll);
    line(tr("Loading…", "در حال بارگذاری…"));
    AppDatabase db = AppDatabase.getInstance(this);
    db.transactionDao()
        .getAllTransactions()
        .observe(
            this,
            t -> {
              transactions = t;
              refresh();
            });
    db.categoryDao()
        .getAllCategories()
        .observe(
            this,
            c -> {
              categories = c;
              refresh();
            });
  }

  private void line(String s) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(17);
    SmartUi.panel(t, 0);
    SmartUi.text(t, false);
    SmartUi.add(panel, t);
  }

  private void refresh() {
    if (transactions == null || categories == null) return;
    final int token = ++generation;
    List<Transaction> ts = new ArrayList<>(transactions);
    Map<Integer, String> names = new HashMap<>();
    for (Category c : categories) names.put(c.getId(), c.getName());
    worker.execute(
        () -> {
          Calendar now = Calendar.getInstance(Locale.US);
          int elapsed = now.get(Calendar.DAY_OF_MONTH),
              days = now.getActualMaximum(Calendar.DAY_OF_MONTH);
          String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(now.getTime());
          List<String> months = new ArrayList<>();
          Calendar cursor = (Calendar) now.clone();
          cursor.set(Calendar.DAY_OF_MONTH, 1);
          cursor.add(Calendar.MONTH, -5);
          for (int i = 0; i < 6; i++) {
            months.add(new SimpleDateFormat("yyyy-MM", Locale.US).format(cursor.getTime()));
            cursor.add(Calendar.MONTH, 1);
          }
          List<Analytics.Entry> es = new ArrayList<>();
          for (Transaction t : ts)
            if (Double.isFinite(t.getAmount()))
              es.add(
                  new Analytics.Entry(
                      t.getDate(),
                      t.getType(),
                      t.getCategoryId(),
                      t.getDescription(),
                      BigDecimal.valueOf(t.getAmountMinor(), 2)));
          Analytics.Result r = Analytics.analyze(es, today, elapsed, days, months);
          AppDatabase db = AppDatabase.getInstance(this);
          BudgetPolicy.Active active =
              BudgetPolicy.at(db.budgetDao().snapshot(), now.getTimeInMillis());
          Budget budget = active.budget;
          double budgetExpense =
              budget == null
                  ? 0
                  : com.fincket.app.util.FinanceMath.sumMinor(
                      db.transactionDao()
                          .getPeriodExpenseAmounts(active.period.start, active.period.end));
          boolean overdue = false;
          for (Debt d : db.debtDao().activeForReminders())
            if (!"RECEIVABLE".equals(d.kind)
                && !d.dueDate.isEmpty()
                && d.dueDate.compareTo(today) < 0) overdue = true;
          Analytics.Month current = r.months.get(months.get(5));
          final int score =
              com.fincket.app.util.FinancialHealth.score(
                  current.income.doubleValue(),
                  current.expense.doubleValue(),
                  budget == null ? 0 : budget.getAmount(),
                  budgetExpense,
                  overdue,
                  r.months.get(months.get(4)).expense.doubleValue());
          runOnUiThread(
              () -> {
                if (!isDestroyed() && token == generation) {
                  render(r, months, names);
                  if (active.conflict) line(getString(R.string.budget_score_skipped));
                  line(
                      tr(
                              "Financial health (informal, partial month): ",
                              "سلامت مالی (شاخص غیررسمی، ماه ناقص): ")
                          + (score < 0
                              ? tr("Insufficient income data", "اطلاعات درآمد ناکافی")
                              : score + " / 100"));
                  if (score >= 0) {
                    ProgressBar health =
                        SmartUi.meter(this);
                    health.setMax(100);
                    health.setProgress(Math.min(100, score));
                    SmartUi.add(panel, health);
                  }
                }
              });
        });
  }

  private void render(Analytics.Result r, List<String> months, Map<Integer, String> names) {
    panel.removeAllViews();
    SmartUi.title(panel, R.string.analytics_title);
    Analytics.Month m = r.months.get(months.get(5)), prev = r.months.get(months.get(4));
    line(tr("Current Gregorian month: ", "ماه میلادی جاری: ") + months.get(5));
    line(tr("Income: ", "درآمد: ") + money(m.income));
    line(tr("Expenses: ", "هزینه: ") + money(m.expense));
    line(tr("Net savings: ", "خالص پس‌انداز: ") + money(m.income.subtract(m.expense)));
    if (m.income.signum() > 0)
      line(
          tr("Savings rate: ", "نرخ پس‌انداز: ")
              + NumberFormat.getNumberInstance()
                  .format(
                      m.income
                          .subtract(m.expense)
                          .multiply(BigDecimal.valueOf(100))
                          .divide(m.income, 2, RoundingMode.HALF_UP))
              + "% ");
    line(tr("Estimated month-end expenses: ", "برآورد هزینه پایان ماه: ") + money(r.forecast));
    if (!r.historical)
      line(
          tr(
              "Limited history; current pace only.",
              "سابقه محدود؛ برآورد فقط بر اساس روند جاری است."));
    if (prev.expense.signum() > 0)
      line(
          tr(
                  "Expense change vs last month (partial current month): ",
                  "تغییر هزینه نسبت به ماه قبل (ماه جاری ناقص): ")
              + NumberFormat.getNumberInstance()
                  .format(
                      m.expense
                          .subtract(prev.expense)
                          .multiply(BigDecimal.valueOf(100))
                          .divide(prev.expense, 2, RoundingMode.HALF_UP))
              + "%");
    BarChart chart = new BarChart(this);
    ArrayList<BarEntry> inc = new ArrayList<>(), out = new ArrayList<>();
    for (int i = 0; i < months.size(); i++) {
      Analytics.Month v = r.months.get(months.get(i));
      inc.add(new BarEntry(i, v.income.floatValue()));
      out.add(new BarEntry(i, v.expense.floatValue()));
    }
    BarDataSet a = new BarDataSet(inc, tr("Income", "درآمد")),
        b = new BarDataSet(out, tr("Expenses", "هزینه"));
    a.setColor(getColor(R.color.income_color));
    b.setColor(getColor(R.color.expense_color));
    BarData data = new BarData(a, b);
    data.setBarWidth(.35f);
    chart.setData(data);
    data.setValueFormatter(
        new com.github.mikephil.charting.formatter.ValueFormatter() {
          @Override
          public String getFormattedValue(float v) {
            return com.fincket.app.util.ExchangeRate.money(AnalyticsActivity.this, v);
          }
        });
    chart
        .getAxisLeft()
        .setValueFormatter(
            new com.github.mikephil.charting.formatter.ValueFormatter() {
              @Override
              public String getFormattedValue(float v) {
                return com.fincket.app.util.ExchangeRate.money(AnalyticsActivity.this, v);
              }
            });
    chart
        .getAxisRight()
        .setValueFormatter(
            new com.github.mikephil.charting.formatter.ValueFormatter() {
              @Override
              public String getFormattedValue(float v) {
                return com.fincket.app.util.ExchangeRate.money(AnalyticsActivity.this, v);
              }
            });
    chart.getXAxis().setValueFormatter(new IndexAxisValueFormatter(months));
    chart.getXAxis().setCenterAxisLabels(true);
    chart.getXAxis().setGranularity(1f);
    chart.getXAxis().setAxisMinimum(0);
    chart.getXAxis().setAxisMaximum(6);
    chart.groupBars(0, .2f, .05f);
    chart.getDescription().setEnabled(false);
    int ink = getColor(R.color.smart_text);
    chart.getXAxis().setTextColor(ink);
    chart.getAxisLeft().setTextColor(ink);
    chart.getAxisRight().setTextColor(ink);
    chart.getLegend().setTextColor(ink);
    a.setValueTextColor(ink);
    b.setValueTextColor(ink);
    chart.setBackgroundResource(R.drawable.finance_panel);
    chart.setExtraOffsets(6, 10, 6, 8);
    panel.addView(
        chart,
        new LinearLayout.LayoutParams(
            -1, (int) (280 * getResources().getDisplayMetrics().density)));
    chart.invalidate();
    line(tr("Expense categories", "دسته‌بندی هزینه‌ها"));
    List<Map.Entry<Integer, BigDecimal>> sorted = new ArrayList<>(r.categories.entrySet());
    sorted.sort((x, y) -> y.getValue().compareTo(x.getValue()));
    for (Map.Entry<Integer, BigDecimal> e : sorted)
      line(
          names.getOrDefault(e.getKey(), tr("Unknown category", "دسته نامشخص"))
              + ": "
              + money(e.getValue()));
    if (!sorted.isEmpty())
      line(
          tr(
              "Review the largest category for possible savings.",
              "برای کاهش هزینه، بزرگ‌ترین دسته هزینه را بررسی کنید."));
    line(
        tr(
            "Unusually high expenses (IQR; at least 4 historical samples)",
            "هزینه‌های غیرعادی (حداقل ۴ نمونه تاریخی)"));
    if (r.unusual.isEmpty())
      line(tr("None detected or insufficient history.", "موردی یافت نشد یا سابقه کافی نیست."));
    for (Analytics.Entry e : r.unusual)
      line(e.date + " — " + names.getOrDefault(e.category, "") + " — " + money(e.amount));
    line(
        tr(
            "Possible recurring expenses (same description and amount in 3 months)",
            "هزینه‌های تکرارشونده احتمالی (شرح و مبلغ یکسان در ۳ ماه)"));
    for (String s : r.recurring) {
      int split = s.lastIndexOf(" | ");
      if (split >= 0)
        line(s.substring(0, split) + " · " + money(new BigDecimal(s.substring(split + 3))));
      else line(s);
    }
    if (r.recurring.isEmpty()) line(tr("None detected.", "موردی یافت نشد."));
    if (m.income.compareTo(m.expense) < 0)
      line(
          tr(
              "Expenses exceed income; review discretionary spending.",
              "هزینه از درآمد بیشتر است؛ مخارج اختیاری را بررسی کنید."));
  }

  @Override
  protected void onDestroy() {
    generation++;
    worker.shutdownNow();
    super.onDestroy();
  }
}
