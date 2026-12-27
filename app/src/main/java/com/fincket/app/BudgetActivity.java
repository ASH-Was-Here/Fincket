package com.fincket.app;

import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.fincket.app.adapter.BudgetAdapter;
import com.fincket.app.data.entity.Budget;
import com.fincket.app.util.BudgetPeriod;
import com.fincket.app.util.BudgetPolicy;
import com.fincket.app.viewmodel.BudgetViewModel;
import com.fincket.app.viewmodel.TransactionViewModel;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class BudgetActivity extends ProtectedActivity
    implements BudgetAdapter.OnBudgetClickListener, BudgetAdapter.OnBudgetLongClickListener {

  private com.fincket.app.util.CurrencyInput currencyInput;
  private BudgetViewModel budgetViewModel;

  private TransactionViewModel transactionViewModel;
  private EditText etBudgetAmount;

  private Spinner spinnerMonth;
  private Spinner spinnerYear;
  private ArrayAdapter<String> yearAdapter;

  private Button btnSaveBudget;
  private Button btnClearBudget;

  private RecyclerView recyclerBudgets;

  private TextView tvEmptyBudgets;
  private TextView tvCurrentBudget;

  private TextView tvBudgetSpent;

  private TextView tvBudgetRemaining;

  private TextView tvBudgetUsage;
  private int statisticsGeneration;

  private BudgetAdapter budgetAdapter;

  private Budget editingBudget = null;

  private List<Budget> currentBudgets = new ArrayList<>();

  private String[] monthNames;
  private boolean formPersian;

  @Override
  protected void onCreate(Bundle savedInstanceState) {

    super.onCreate(savedInstanceState);
    if (!contentReady) return;
    monthNames =
        new String[] {
          getString(R.string.phase3_79),
          getString(R.string.phase3_80),
          getString(R.string.phase3_81),
          getString(R.string.phase3_82),
          getString(R.string.phase3_83),
          getString(R.string.phase3_84),
          getString(R.string.phase3_85),
          getString(R.string.phase3_86),
          getString(R.string.phase3_87),
          getString(R.string.phase3_88),
          getString(R.string.phase3_89),
          getString(R.string.phase3_90)
        };

    setContentView(R.layout.activity_budget);

    initializeViews();
    currencyInput.restoreState(savedInstanceState);

    SmartUi.insets(findViewById(R.id.budgetScroll));
    formPersian =
        savedInstanceState == null
            ? BudgetPeriod.persian(this)
            : savedInstanceState.getBoolean("formPersian");
    setupSpinners();
    Button calendarButton = findViewById(R.id.budgetCalendar);
    calendarButton.setText(formPersian ? R.string.budget_calendar_fa : R.string.budget_calendar_en);
    calendarButton.setOnClickListener(
        v ->
            SmartUi.dialog(this)
                .setTitle(R.string.budget_calendar_title)
                .setSingleChoiceItems(
                    new String[] {
                      getString(R.string.budget_calendar_en), getString(R.string.budget_calendar_fa)
                    },
                    formPersian ? 1 : 0,
                    (dialog, which) -> {
                      dialog.dismiss();
                      if (formPersian == (which == 1) && BudgetPeriod.persian(this) == formPersian)
                        return;
                      formPersian = which == 1;
                      BudgetPeriod.select(this, formPersian);
                      calendarButton.setText(
                          formPersian ? R.string.budget_calendar_fa : R.string.budget_calendar_en);
                      setupSpinners();
                      com.fincket.app.notification.BudgetReminderScheduler.scheduleReminder(this);
                    })
                .setNegativeButton(android.R.string.cancel, null)
                .show());
    if (savedInstanceState != null && savedInstanceState.getInt("editingId") != 0) {
      editingBudget = new Budget(savedInstanceState.getDouble("baseAmount"), 1, 1);
      editingBudget.setId(savedInstanceState.getInt("editingId"));
      currencyInput.setBase(java.math.BigDecimal.valueOf(editingBudget.getAmount()));
      btnSaveBudget.setText(R.string.phase3_71);
    }
    setupRecyclerView();

    setupViewModel();

    setupSaveButton();

    setupClearButton();
  }

  @Override
  protected void onSaveInstanceState(Bundle state) {
    if (contentReady) currencyInput.saveState(state);
    state.putBoolean("formPersian", formPersian);
    if (editingBudget != null) {
      state.putInt("editingId", editingBudget.getId());
      state.putDouble("baseAmount", editingBudget.getAmount());
    }
    super.onSaveInstanceState(state);
  }

  @Override
  protected void onResume() {
    super.onResume();
    if (!contentReady) return;
    updateBudgetStatistics(currentBudgets);
  }

  private void initializeViews() {

    etBudgetAmount = findViewById(R.id.etBudgetAmount);
    currencyInput = new com.fincket.app.util.CurrencyInput(etBudgetAmount);

    spinnerMonth = findViewById(R.id.spinnerMonth);

    spinnerYear = findViewById(R.id.spinnerYear);

    btnSaveBudget = findViewById(R.id.btnSaveBudget);

    btnClearBudget = findViewById(R.id.btnClearBudget);

    recyclerBudgets = findViewById(R.id.recyclerBudgets);

    tvEmptyBudgets = findViewById(R.id.tvEmptyBudgets);

    tvCurrentBudget = findViewById(R.id.tvCurrentBudget);
    tvBudgetSpent = findViewById(R.id.tvBudgetSpent);

    tvBudgetRemaining = findViewById(R.id.tvBudgetRemaining);

    tvBudgetUsage = findViewById(R.id.tvBudgetUsage);
  }

  private void setupSpinners() {

    ArrayAdapter<String> monthAdapter =
        new ArrayAdapter<>(
            this,
            android.R.layout.simple_spinner_item,
            formPersian
                ? getResources().getStringArray(R.array.persian_budget_months)
                : monthNames);

    monthAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

    spinnerMonth.setAdapter(monthAdapter);

    BudgetPeriod period = BudgetPeriod.current(formPersian);
    int currentMonth = period.month - 1;

    spinnerMonth.setSelection(currentMonth);

    List<String> years = new ArrayList<>();

    int currentYear = period.year;

    for (int year = currentYear - 2; year <= currentYear + 3; year++) {

      years.add(String.valueOf(year));
    }

    yearAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, years);

    yearAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

    spinnerYear.setAdapter(yearAdapter);

    spinnerYear.setSelection(2);
  }

  private void setupRecyclerView() {

    budgetAdapter = new BudgetAdapter(this, this);

    recyclerBudgets.setLayoutManager(new LinearLayoutManager(this));

    recyclerBudgets.setAdapter(budgetAdapter);
  }

  private void setupViewModel() {

    budgetViewModel = new ViewModelProvider(this).get(BudgetViewModel.class);

    transactionViewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

    budgetViewModel
        .getAllBudgets()
        .observe(
            this,
            budgets -> {
              if (budgets == null) {
                currentBudgets = new ArrayList<>();
              } else {
                currentBudgets = budgets;
              }

              budgetAdapter.setBudgets(currentBudgets);

              updateEmptyState(currentBudgets);

              updateBudgetStatistics(currentBudgets);
            });
    transactionViewModel
        .getAllTransactions()
        .observe(
            this,
            transactions -> {
              updateBudgetStatistics(currentBudgets);
            });
  }

  private void updateEmptyState(List<Budget> budgets) {

    if (budgets == null || budgets.isEmpty()) {

      tvEmptyBudgets.setVisibility(TextView.VISIBLE);

      recyclerBudgets.setVisibility(RecyclerView.GONE);

    } else {

      tvEmptyBudgets.setVisibility(TextView.GONE);

      recyclerBudgets.setVisibility(RecyclerView.VISIBLE);
    }
  }

  private void updateBudgetStatistics(List<Budget> budgets) {
    final int generation = ++statisticsGeneration;
    android.widget.ProgressBar progress = findViewById(R.id.budgetProgress);
    TextView forecast = findViewById(R.id.budgetForecast);
    TextView status = findViewById(R.id.budgetStatus);
    TextView activeLabel = findViewById(R.id.activeBudgetPeriod);
    BudgetPolicy.Active active = BudgetPolicy.today(budgets);
    Budget currentBudget = active.budget;
    if (currentBudget == null) {
      activeLabel.setText(R.string.phase3_29);
      tvCurrentBudget.setText(active.conflict ? R.string.budget_conflict : R.string.phase3_75);
      progress.setProgress(0);
      forecast.setText(active.conflict ? R.string.budget_resolve : R.string.p4_no_budget);
      status.setText("");
      tvBudgetSpent.setText("");
      tvBudgetRemaining.setText("");
      tvBudgetUsage.setText("");
      return;
    }
    BudgetPeriod period = active.period;
    activeLabel.setText(getString(R.string.budget_period_label, getString(R.string.phase3_29),
        getString(period.persian ? R.string.budget_calendar_fa : R.string.budget_calendar_en),
        period.key()));
    tvCurrentBudget.setText(
        com.fincket.app.util.ExchangeRate.money(this, currentBudget.getAmount()));
    double budgetAmount = currentBudget.getAmount();

    transactionViewModel.getPeriodExpenses(
        period.start,
        period.end,
        spent -> {
          runOnUiThread(
              () -> {
                if (generation != statisticsGeneration || isFinishing() || isDestroyed()) return;
                double remaining = com.fincket.app.util.FinanceMath.subtract(budgetAmount, spent);

                double usage = 0;

                if (budgetAmount > 0) {

                  usage = (spent / budgetAmount) * 100;
                }

                progress.setProgress(
                    com.fincket.app.util.BudgetForecast.progress(spent, budgetAmount));
                if (budgetAmount > 0 && Double.isFinite(spent) && spent >= 0) {
                  double projected =
                      com.fincket.app.util.BudgetForecast.projected(spent, period.day, period.days);
                  forecast.setText(
                      getString(
                          R.string.p4_forecast,
                          com.fincket.app.util.ExchangeRate.money(this, projected)));
                  status.setText(
                      usage > 100
                          ? R.string.p4_over
                          : usage >= 100
                              ? R.string.p4_limit
                              : projected > budgetAmount ? R.string.p4_risk : R.string.p4_ok);
                } else {
                  forecast.setText(R.string.p4_no_budget);
                  status.setText("");
                }
                tvBudgetSpent.setText(
                    getString(
                        R.string.phase3_69, com.fincket.app.util.ExchangeRate.money(this, spent)));

                tvBudgetRemaining.setText(
                    getString(
                        R.string.phase3_68,
                        com.fincket.app.util.ExchangeRate.money(this, remaining)));

                tvBudgetUsage.setText(
                    String.format(Locale.getDefault(), getString(R.string.phase3_70), usage));
              });
        });
  }

  private void setupSaveButton() {

    btnSaveBudget.setOnClickListener(view -> saveBudget());
  }

  private void setupClearButton() {

    btnClearBudget.setOnClickListener(view -> clearForm());
  }

  private void saveBudget() {

    String amountText = etBudgetAmount.getText().toString().trim();

    if (amountText.isEmpty()) {

      etBudgetAmount.setError(getString(R.string.phase3_67));

      return;
    }

    double amount;

    try {

      amount = currencyInput.amount();

    } catch (NumberFormatException e) {

      etBudgetAmount.setError(getString(R.string.phase3_45));

      return;
    }

    if (amount <= 0) {

      etBudgetAmount.setError(getString(R.string.phase3_43));

      return;
    }

    int month = spinnerMonth.getSelectedItemPosition() + 1;

    int year = Integer.parseInt(spinnerYear.getSelectedItem().toString());

    // Do not mutate an observed row before Room accepts the edit.
    Budget candidate = new Budget(amount, month, year);
    if (editingBudget != null) candidate.setId(editingBudget.getId());
    setFormEnabled(false);
    BudgetViewModel.SaveCallback result =
        (ok, message) ->
            runOnUiThread(
                () -> {
                  if (isFinishing() || isDestroyed()) return;
                  setFormEnabled(true);
                  if (ok) {
                    clearForm();
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                  } else {
                    SmartUi.dialog(this)
                        .setTitle(R.string.monthly_budget)
                        .setMessage(message)
                        .setPositiveButton(android.R.string.ok, null)
                        .show();
                  }
                });
    if (editingBudget == null) budgetViewModel.insert(candidate, result);
    else budgetViewModel.update(candidate, result);
  }

  private void setFormEnabled(boolean enabled) {
    btnSaveBudget.setEnabled(enabled);
    btnClearBudget.setEnabled(enabled);
    etBudgetAmount.setEnabled(enabled);
    spinnerMonth.setEnabled(enabled);
    spinnerYear.setEnabled(enabled);
    findViewById(R.id.budgetCalendar).setEnabled(enabled);
  }

  private void clearForm() {

    editingBudget = null;

    currencyInput.clear();
    btnSaveBudget.setText(R.string.phase3_32);
    formPersian = BudgetPeriod.persian(this);
    ((Button) findViewById(R.id.budgetCalendar))
        .setText(formPersian ? R.string.budget_calendar_fa : R.string.budget_calendar_en);
    setupSpinners();
  }

  @Override
  public void onBudgetClick(Budget budget) {

    if (!btnSaveBudget.isEnabled()) return;
    editingBudget = budget;
    formPersian = BudgetPeriod.isPersianYear(budget.getYear());
    ((Button) findViewById(R.id.budgetCalendar))
        .setText(formPersian ? R.string.budget_calendar_fa : R.string.budget_calendar_en);
    setupSpinners();
    if (yearAdapter.getPosition(String.valueOf(budget.getYear())) < 0)
      yearAdapter.add(String.valueOf(budget.getYear()));

    currencyInput.setBase(java.math.BigDecimal.valueOf(budget.getAmount()));

    if (budget.getMonth() >= 1 && budget.getMonth() <= 12) {

      spinnerMonth.setSelection(budget.getMonth() - 1);
    }

    if (spinnerYear.getAdapter() != null) {

      for (int i = 0; i < spinnerYear.getAdapter().getCount(); i++) {

        String yearText = spinnerYear.getAdapter().getItem(i).toString();

        if (Integer.parseInt(yearText) == budget.getYear()) {

          spinnerYear.setSelection(i);

          break;
        }
      }
    }

    btnSaveBudget.setText(getString(R.string.phase3_71));

    etBudgetAmount.requestFocus();
  }

  @Override
  public void onBudgetLongClick(Budget budget) {

    if (!btnSaveBudget.isEnabled()) return;
    SmartUi.dialog(this)
        .setTitle(getString(R.string.phase3_66))
        .setMessage(getString(R.string.phase3_65))
        .setNegativeButton(getString(R.string.phase3_56), null)
        .setPositiveButton(
            getString(R.string.phase3_38),
            (dialog, which) -> {
              budgetViewModel.delete(
                  budget,
                  (success, message) -> {
                    runOnUiThread(
                        () -> {
                          if (isDestroyed() || isFinishing()) return;
                          if (success
                              && editingBudget != null
                              && editingBudget.getId() == budget.getId()) clearForm();
                          Toast.makeText(BudgetActivity.this, message, Toast.LENGTH_SHORT).show();
                        });
                  });
            })
        .show();
  }
}
