package com.fincket.app;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.fincket.app.adapter.TransactionAdapter;
import com.fincket.app.data.entity.Budget;
import com.fincket.app.data.entity.Category;
import com.fincket.app.data.entity.Transaction;
import com.fincket.app.notification.BudgetNotificationHelper;
import com.fincket.app.notification.BudgetReminderScheduler;
import com.fincket.app.notification.TransactionNotificationHelper;
import com.fincket.app.notification.TransactionReminderScheduler;
import com.fincket.app.util.BudgetForecast;
import com.fincket.app.util.BudgetPeriod;
import com.fincket.app.util.BudgetPolicy;
import com.fincket.app.viewmodel.BudgetViewModel;
import com.fincket.app.viewmodel.CategoryViewModel;
import com.fincket.app.viewmodel.TransactionViewModel;
import com.github.mikephil.charting.charts.BarChart;
import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter;
import com.github.mikephil.charting.formatter.PercentFormatter;
import com.google.android.material.navigation.NavigationView;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends ProtectedActivity
    implements TransactionAdapter.OnTransactionClickListener,
        TransactionAdapter.OnTransactionLongClickListener {

  private TransactionViewModel transactionViewModel;
  private CategoryViewModel categoryViewModel;
  private BudgetViewModel budgetViewModel;

  private final int settingsVersion = FincketApp.uiVersion;
  private Button btnAddTransaction;

  private RecyclerView recyclerTransactions;

  private TextView tvEmptyTransactions;
  private TextView tvBalance;
  private TextView tvIncome;
  private TextView tvExpenses;
  private TextView tvBudget;
  private TextView tvViewAll;

  private ProgressBar progressBudget;

  private BarChart chartIncomeExpenses;
  private PieChart chartExpensesByCategory;

  private TransactionAdapter transactionAdapter;

  private ActivityResultLauncher<String> notificationPermissionLauncher;

  private List<Transaction> currentTransactions = new ArrayList<>();

  private List<Category> currentCategories = new ArrayList<>();

  @Override
  protected void onCreate(Bundle savedInstanceState) {

    setTheme(R.style.Theme_Fincket);
    super.onCreate(savedInstanceState);
    if (!contentReady) return;

    setContentView(R.layout.activity_main);
    SmartUi.insets(findViewById(R.id.homeSafeArea));
    setupDrawer();
    if (FincketApp.prefs(this).getBoolean("mask", false)) {
      for (int id :
          new int[] {
            R.id.chartIncomeExpenses,
            R.id.chartExpensesByCategory,
            R.id.recyclerTransactions,
            R.id.progressBudget
          }) findViewById(id).setVisibility(View.GONE);
    }
    findViewById(R.id.btnAnalytics)
        .setOnClickListener(v -> startActivity(new Intent(this, AnalyticsActivity.class)));
    com.fincket.app.notification.SmartReminder.schedule(this);
    findViewById(R.id.btnRateStatus)
        .setOnClickListener(
            v ->
                SmartUi.dialog(this)
                    .setTitle(R.string.dashboard_rate)
                    .setMessage(com.fincket.app.util.ExchangeRate.status(this))
                    .setPositiveButton(android.R.string.ok, null)
                    .show());
    findViewById(R.id.btnLanguage)
        .setOnClickListener(
            v -> {
              int current = com.fincket.app.util.ExchangeRate.english(this) ? 0 : 1;
              SmartUi.dialog(this)
                  .setTitle(R.string.phase3_91)
                  .setSingleChoiceItems(
                      new String[] {"English", "فارسی"},
                      current,
                      (dialog, which) -> {
                        dialog.dismiss();
                        if (which != current)
                          androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                              androidx.core.os.LocaleListCompat.forLanguageTags(
                                  which == 0 ? "en" : "fa"));
                      })
                  .setNegativeButton(android.R.string.cancel, null)
                  .show();
            });

    createNotificationChannels();

    scheduleNotifications();

    setupNotificationPermission();

    initializeViews();

    setupRecyclerView();

    setupAddTransactionButton();

    findViewById(R.id.budgetCard)
        .setOnClickListener(v -> startActivity(new Intent(this, BudgetActivity.class)));

    setupViewAllButton();

    setupIncomeExpensesChart();

    setupExpensesByCategoryChart();

    setupViewModel();
  }

  // INITIALIZATION
  private final android.os.Handler rateHandler =
      new android.os.Handler(android.os.Looper.getMainLooper());
  private final Runnable rateTick =
      new Runnable() {
        public void run() {
          if (com.fincket.app.util.ExchangeRate.wantsUsd(MainActivity.this)) {

            com.fincket.app.util.ExchangeRate.refresh(
                MainActivity.this,
                () -> {
                  if (!isFinishing() && !isDestroyed()) {
                    if (getLifecycle()
                        .getCurrentState()
                        .isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) recreate();
                    else FincketApp.uiVersion++;
                  }
                });
          }
          rateHandler.postDelayed(this, 900000L);
        }
      };

  @Override
  protected void onResume() {
    super.onResume();
    if (!contentReady) return;
    if (settingsVersion != FincketApp.uiVersion) {
      recreate();
      return;
    }
    rateHandler.post(rateTick);
    if (budgetViewModel != null) updateDashboardBudget(budgetViewModel.getAllBudgets().getValue());
  }

  @Override
  protected void onPause() {
    rateHandler.removeCallbacks(rateTick);
    super.onPause();
  }

  private void initializeViews() {

    btnAddTransaction = findViewById(R.id.btnAddTransaction);

    recyclerTransactions = findViewById(R.id.recyclerTransactions);

    tvEmptyTransactions = findViewById(R.id.tvEmptyTransactions);

    tvBalance = findViewById(R.id.tvBalance);

    tvIncome = findViewById(R.id.tvIncome);

    tvExpenses = findViewById(R.id.tvExpenses);

    tvBudget = findViewById(R.id.tvBudget);

    progressBudget = findViewById(R.id.progressBudget);

    chartIncomeExpenses = findViewById(R.id.chartIncomeExpenses);

    chartExpensesByCategory = findViewById(R.id.chartExpensesByCategory);

    tvViewAll = findViewById(R.id.tvViewAll);
  }

  private void setupRecyclerView() {

    transactionAdapter = new TransactionAdapter(this, this);

    recyclerTransactions.setLayoutManager(new LinearLayoutManager(this));

    recyclerTransactions.setAdapter(transactionAdapter);
  }

  // VIEW MODELS
  private void setupViewModel() {

    transactionViewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

    transactionViewModel
        .writeState()
        .observe(
            this,
            state -> {
              if (state == TransactionViewModel.Write.DELETED
                  || state == TransactionViewModel.Write.FAILED) {
                transactionViewModel.consumed();
                android.widget.Toast.makeText(
                        this,
                        state == TransactionViewModel.Write.DELETED
                            ? R.string.phase3_78
                            : R.string.write_failed,
                        android.widget.Toast.LENGTH_LONG)
                    .show();
              }
            });
    categoryViewModel = new ViewModelProvider(this).get(CategoryViewModel.class);

    budgetViewModel = new ViewModelProvider(this).get(BudgetViewModel.class);

    observeCategories();

    observeTransactions();

    observeBudgets();
  }

  private void observeCategories() {

    categoryViewModel
        .getAllCategories()
        .observe(
            this,
            categories -> {
              transactionAdapter.setCategories(categories);

              currentCategories = categories != null ? categories : new ArrayList<>();

              updateExpensesByCategoryChart(currentTransactions, currentCategories);
            });
  }

  private void observeTransactions() {

    transactionViewModel
        .getAllTransactions()
        .observe(
            this,
            transactions -> {
              transactionAdapter.setTransactions(
                  transactions == null
                      ? null
                      : transactions.subList(0, Math.min(5, transactions.size())));

              currentTransactions = transactions != null ? transactions : new ArrayList<>();

              updateDashboard(currentTransactions);

              updateIncomeExpensesChart(currentTransactions);

              updateExpensesByCategoryChart(currentTransactions, currentCategories);

              updateCurrentBudgetProgress();

              updateTransactionEmptyState(currentTransactions);
            });
  }

  private void observeBudgets() {

    budgetViewModel
        .getAllBudgets()
        .observe(
            this,
            budgets -> {
              updateDashboardBudget(budgets);
            });
  }

  // DASHBOARD
  private void updateDashboard(List<Transaction> transactions) {

    if (transactions == null || transactions.isEmpty()) {

      tvBalance.setText(formatAmount(0));

      tvIncome.setText(formatAmount(0));

      tvExpenses.setText(formatAmount(0));

      return;
    }

    BigDecimal totalIncome = BigDecimal.ZERO;
    BigDecimal totalExpenses = BigDecimal.ZERO;

    for (Transaction transaction : transactions) {

      if (transaction == null) {
        continue;
      }

      String type = transaction.getType();

      if (type != null && type.equalsIgnoreCase("Income")) {

        totalIncome = totalIncome.add(BigDecimal.valueOf(transaction.getAmountMinor(), 2));

      } else if (type != null && type.equalsIgnoreCase("Expense")) {

        totalExpenses = totalExpenses.add(BigDecimal.valueOf(transaction.getAmountMinor(), 2));
      }
    }

    BigDecimal balance = totalIncome.subtract(totalExpenses);

    tvIncome.setText(formatAmount(totalIncome));

    tvExpenses.setText(formatAmount(totalExpenses));

    tvBalance.setText(formatAmount(balance));
  }

  private void updateTransactionEmptyState(List<Transaction> transactions) {

    if (FincketApp.prefs(this).getBoolean("mask", false)) {
      tvEmptyTransactions.setVisibility(View.GONE);
      recyclerTransactions.setVisibility(View.GONE);
      return;
    }
    if (transactions == null || transactions.isEmpty()) {
      tvEmptyTransactions.setVisibility(View.VISIBLE);

      recyclerTransactions.setVisibility(View.GONE);

    } else {

      tvEmptyTransactions.setVisibility(View.GONE);

      recyclerTransactions.setVisibility(View.VISIBLE);
    }
  }

  // BUDGET
  private void updateDashboardBudget(List<Budget> budgets) {
    BudgetPolicy.Active active = BudgetPolicy.today(budgets);
    int progress = 0;
    String label;
    if (active.conflict) {
      label = getString(R.string.budget_conflict_home);
    } else if (active.budget == null) {
      label = getString(R.string.phase3_75);
    } else {
      BudgetPeriod period = active.period;
      BigDecimal sum = BigDecimal.ZERO;
      for (Transaction row : currentTransactions) {
        if (row != null
            && "Expense".equalsIgnoreCase(row.getType())
            && period.contains(row.getDate())
            && Double.isFinite(row.getAmount())) {
          sum = sum.add(BigDecimal.valueOf(row.getAmountMinor(), 2));
        }
      }
      double limit = active.budget.getAmount();
      double spent = sum.doubleValue();
      progress = BudgetForecast.progress(spent, limit);
      String usage = getString(R.string.phase3_70, limit > 0 ? spent / limit * 100 : 0d);
      label =
          formatAmount(limit)
              + " · "
              + usage
              + "\n"
              + getString(
                  period.persian ? R.string.budget_calendar_fa : R.string.budget_calendar_en)
              + " "
              + period.key();
    }
    if (FincketApp.prefs(this).getBoolean("mask", false) && active.budget != null)
      label = getString(R.string.masked);
    tvBudget.setText(label);
    progressBudget.setProgress(progress);
    findViewById(R.id.budgetCard).setContentDescription(getString(R.string.budget_open, label));
  }

  private void updateCurrentBudgetProgress() {
    updateDashboardBudget(budgetViewModel.getAllBudgets().getValue());
  }

  // BAR CHART
  private void setupIncomeExpensesChart() {

    chartIncomeExpenses.getDescription().setEnabled(false);

    chartIncomeExpenses.setDrawGridBackground(false);

    chartIncomeExpenses.setDrawBarShadow(false);

    chartIncomeExpenses.setFitBars(true);

    chartIncomeExpenses.setTouchEnabled(true);

    chartIncomeExpenses.setDragEnabled(true);

    chartIncomeExpenses.setScaleEnabled(false);

    chartIncomeExpenses.setPinchZoom(false);

    chartIncomeExpenses.getLegend().setEnabled(true);

    chartIncomeExpenses.getAxisRight().setEnabled(false);

    chartIncomeExpenses.getAxisLeft().setAxisMinimum(0f);

    XAxis xAxis = chartIncomeExpenses.getXAxis();

    xAxis.setPosition(XAxis.XAxisPosition.BOTTOM);

    xAxis.setGranularity(1f);

    xAxis.setGranularityEnabled(true);

    xAxis.setDrawGridLines(false);

    chartIncomeExpenses.getAxisLeft().setDrawGridLines(false);

    int ink = getColor(R.color.text_primary);
    chartIncomeExpenses.getXAxis().setTextColor(ink);
    chartIncomeExpenses.getAxisLeft().setTextColor(ink);
    chartIncomeExpenses.getLegend().setTextColor(ink);
    chartIncomeExpenses.animateY(700);
  }

  private void updateIncomeExpensesChart(List<Transaction> transactions) {

    BigDecimal totalIncome = BigDecimal.ZERO;
    BigDecimal totalExpenses = BigDecimal.ZERO;

    if (transactions != null) {

      for (Transaction transaction : transactions) {

        if (transaction == null) {
          continue;
        }

        String type = transaction.getType();

        if (type != null && type.equalsIgnoreCase("Income")) {

          totalIncome = totalIncome.add(BigDecimal.valueOf(transaction.getAmountMinor(), 2));

        } else if (type != null && type.equalsIgnoreCase("Expense")) {

          totalExpenses = totalExpenses.add(BigDecimal.valueOf(transaction.getAmountMinor(), 2));
        }
      }
    }

    ArrayList<BarEntry> incomeEntries = new ArrayList<>();

    ArrayList<BarEntry> expenseEntries = new ArrayList<>();

    incomeEntries.add(new BarEntry(0f, totalIncome.floatValue()));

    expenseEntries.add(new BarEntry(1f, totalExpenses.floatValue()));

    BarDataSet incomeDataSet = new BarDataSet(incomeEntries, getString(R.string.income));

    BarDataSet expenseDataSet = new BarDataSet(expenseEntries, getString(R.string.phase3_74));

    incomeDataSet.setColor(getColor(R.color.income_color));

    expenseDataSet.setColor(getColor(R.color.expense_color));

    incomeDataSet.setDrawValues(true);

    expenseDataSet.setDrawValues(true);

    BarData barData = new BarData(incomeDataSet, expenseDataSet);

    barData.setValueTextColor(getColor(R.color.text_primary));
    barData.setBarWidth(0.35f);
    barData.setValueFormatter(
        new com.github.mikephil.charting.formatter.ValueFormatter() {
          @Override
          public String getFormattedValue(float v) {
            return com.fincket.app.util.ExchangeRate.money(MainActivity.this, v);
          }
        });
    chartIncomeExpenses
        .getAxisLeft()
        .setValueFormatter(
            new com.github.mikephil.charting.formatter.ValueFormatter() {
              @Override
              public String getFormattedValue(float v) {
                return com.fincket.app.util.ExchangeRate.money(MainActivity.this, v);
              }
            });
    chartIncomeExpenses
        .getAxisRight()
        .setValueFormatter(
            new com.github.mikephil.charting.formatter.ValueFormatter() {
              @Override
              public String getFormattedValue(float v) {
                return com.fincket.app.util.ExchangeRate.money(MainActivity.this, v);
              }
            });

    chartIncomeExpenses.setData(barData);

    chartIncomeExpenses
        .getXAxis()
        .setValueFormatter(
            new IndexAxisValueFormatter(
                new String[] {getString(R.string.income), getString(R.string.phase3_74)}));

    chartIncomeExpenses.getXAxis().setLabelCount(2);

    chartIncomeExpenses.groupBars(-0.5f, 0.1f, 0.05f);

    chartIncomeExpenses.invalidate();
  }

  // PIE CHART
  private void setupExpensesByCategoryChart() {

    chartExpensesByCategory.setUsePercentValues(true);

    chartExpensesByCategory.getDescription().setEnabled(false);

    chartExpensesByCategory.setDrawHoleEnabled(true);

    chartExpensesByCategory.setHoleRadius(58f);

    chartExpensesByCategory.setTransparentCircleRadius(63f);

    chartExpensesByCategory.setCenterText(getString(R.string.phase3_74));

    chartExpensesByCategory.setCenterTextSize(16f);

    chartExpensesByCategory.setEntryLabelTextSize(11f);

    chartExpensesByCategory.setDrawEntryLabels(false);

    chartExpensesByCategory.getLegend().setEnabled(true);

    chartExpensesByCategory.setRotationEnabled(true);

    chartExpensesByCategory.setHighlightPerTapEnabled(true);

    chartExpensesByCategory.setHoleColor(getColor(R.color.card_background));
    chartExpensesByCategory.setCenterTextColor(getColor(R.color.text_primary));
    chartExpensesByCategory.getLegend().setTextColor(getColor(R.color.text_primary));
    chartExpensesByCategory.getLegend().setWordWrapEnabled(true);
    chartExpensesByCategory.animateY(700);
  }

  private void updateExpensesByCategoryChart(
      List<Transaction> transactions, List<Category> categories) {

    Map<Integer, String> categoryMap = new HashMap<>();

    if (categories != null) {

      for (Category category : categories) {

        if (category == null) {
          continue;
        }

        categoryMap.put(category.getId(), category.getName());
      }
    }

    Map<String, BigDecimal> expensesByCategory = new LinkedHashMap<>();

    if (transactions != null) {

      for (Transaction transaction : transactions) {

        if (transaction == null) {
          continue;
        }

        if (transaction.getType() == null || !transaction.getType().equalsIgnoreCase("Expense")) {
          continue;
        }

        String categoryName = categoryMap.get(transaction.getCategoryId());

        if (categoryName == null || categoryName.isEmpty()) {

          categoryName = getString(R.string.phase3_77);
        }

        BigDecimal currentAmount = expensesByCategory.get(categoryName);
        if (currentAmount == null) currentAmount = BigDecimal.ZERO;
        expensesByCategory.put(
            categoryName, currentAmount.add(BigDecimal.valueOf(transaction.getAmountMinor(), 2)));
      }
    }

    BigDecimal total = BigDecimal.ZERO;
    ArrayList<PieEntry> entries = new ArrayList<>();

    for (Map.Entry<String, BigDecimal> entry : expensesByCategory.entrySet()) {

      if (entry.getValue().signum() > 0) {
        total = total.add(entry.getValue());

        entries.add(new PieEntry(entry.getValue().floatValue(), entry.getKey()));
      }
    }

    if (entries.isEmpty()) {

      chartExpensesByCategory.clear();

      chartExpensesByCategory.setCenterText(getString(R.string.phase3_76));

      chartExpensesByCategory.invalidate();

      return;
    }

    PieDataSet dataSet = new PieDataSet(entries, "");

    dataSet.setSliceSpace(3f);

    dataSet.setSelectionShift(6f);

    dataSet.setValueTextSize(11f);

    dataSet.setValueFormatter(new PercentFormatter(chartExpensesByCategory));

    dataSet.setColors(getResources().getIntArray(R.array.chart_colors));

    PieData pieData = new PieData(dataSet);

    chartExpensesByCategory.setCenterText(
        getString(R.string.phase3_74)
            + "\n"
            + com.fincket.app.util.ExchangeRate.money(this, total));

    chartExpensesByCategory.setData(pieData);

    pieData.notifyDataChanged();
    chartExpensesByCategory.notifyDataSetChanged();
    chartExpensesByCategory.highlightValues(null);

    chartExpensesByCategory.invalidate();
  }

  // NAVIGATION
  private void setupAddTransactionButton() {

    btnAddTransaction.setOnClickListener(
        view -> {
          Intent intent = new Intent(MainActivity.this, AddTransactionActivity.class);

          startActivity(intent);
        });
  }

  private void setupDrawer() {
    DrawerLayout drawer = findViewById(R.id.homeDrawer);
    NavigationView menu = findViewById(R.id.navigationPanel);
    menu.getHeaderView(0)
        .findViewById(R.id.openPreferences)
        .setOnClickListener(
            v -> {
              drawer.closeDrawer(GravityCompat.START, false);
              startActivity(new Intent(this, PreferencesActivity.class));
            });
    drawer.setDrawerTitle(GravityCompat.START, getString(R.string.open_navigation));
    findViewById(R.id.openDrawer).setOnClickListener(v -> drawer.openDrawer(GravityCompat.START));
    OnBackPressedCallback closeDrawer =
        new OnBackPressedCallback(false) {
          @Override
          public void handleOnBackPressed() {
            drawer.closeDrawer(GravityCompat.START);
          }
        };
    getOnBackPressedDispatcher().addCallback(this, closeDrawer);
    drawer.addDrawerListener(
        new DrawerLayout.SimpleDrawerListener() {
          @Override
          public void onDrawerSlide(View view, float offset) {
            closeDrawer.setEnabled(offset > 0);
          }

          @Override
          public void onDrawerOpened(View view) {
            closeDrawer.setEnabled(true);
          }

          @Override
          public void onDrawerClosed(View view) {
            closeDrawer.setEnabled(false);
          }
        });
    menu.setNavigationItemSelectedListener(
        item -> {
          int id = item.getItemId();
          drawer.closeDrawer(GravityCompat.START, false);
          if (id == R.id.navReceipt) startActivity(new Intent(this, ReceiptScannerActivity.class));
          else if (id == R.id.navDebts) startActivity(new Intent(this, DebtActivity.class));
          else if (id == R.id.navGoals)
            startActivity(new Intent(this, FinancialGoalsActivity.class));
          else if (id == R.id.navCategories)
            startActivity(new Intent(this, CategoriesActivity.class));
          else if (id == R.id.navReminders)
            com.fincket.app.notification.SmartReminder.settings(this);
          else if (id == R.id.navBackup) startActivity(new Intent(this, BackupActivity.class));
          else if (id == R.id.navReport)
            startActivity(new Intent(this, ReportProblemActivity.class));
          else return false;
          return true;
        });
  }

  private void setupViewAllButton() {

    tvViewAll.setOnClickListener(
        view -> {
          Intent intent = new Intent(MainActivity.this, AllTransactionsActivity.class);

          startActivity(intent);
        });
  }

  // NOTIFICATIONS
  private void createNotificationChannels() {

    BudgetNotificationHelper.createNotificationChannel(this);

    TransactionNotificationHelper.createNotificationChannel(this);
  }

  private void scheduleNotifications() {

    BudgetReminderScheduler.scheduleReminder(this);

    TransactionReminderScheduler.scheduleReminder(this);
  }

  private void setupNotificationPermission() {

    notificationPermissionLauncher =
        registerForActivityResult(
            new ActivityResultContracts.RequestPermission(),
            isGranted ->
                FincketApp.prefs(this).edit().putBoolean("asked_notifications", true).apply());

    requestNotificationPermission();
  }

  private void requestNotificationPermission() {

    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {

      if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
              != PackageManager.PERMISSION_GRANTED
          && !FincketApp.prefs(this).getBoolean("asked_notifications", false)) {

        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
      }
    }
  }

  // UTILITIES
  private String formatAmount(double amount) {
    return formatAmount(BigDecimal.valueOf(amount));
  }

  private String formatAmount(BigDecimal amount) {

    return FincketApp.prefs(this).getBoolean("mask", false)
        ? "••••"
        : com.fincket.app.util.ExchangeRate.money(this, amount);
  }

  // TRANSACTION ACTIONS
  @Override
  public void onTransactionClick(Transaction transaction) {

    Intent intent = new Intent(MainActivity.this, AddTransactionActivity.class);

    intent.putExtra("transaction_id", transaction.getId());

    startActivity(intent);
  }

  @Override
  public void onTransactionLongClick(Transaction transaction) {

    SmartUi.dialog(this)
        .setTitle(getString(R.string.phase3_73))
        .setMessage(getString(R.string.phase3_72))
        .setNegativeButton(getString(R.string.phase3_56), null)
        .setPositiveButton(
            getString(R.string.phase3_38),
            (dialog, which) -> {
              transactionViewModel.delete(transaction);
            })
        .show();
  }
}
