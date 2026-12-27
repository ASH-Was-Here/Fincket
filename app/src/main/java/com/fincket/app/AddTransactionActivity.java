package com.fincket.app;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.RadioButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.lifecycle.ViewModelProvider;
import com.fincket.app.data.entity.Category;
import com.fincket.app.data.entity.Transaction;
import com.fincket.app.viewmodel.CategoryViewModel;
import com.fincket.app.viewmodel.TransactionViewModel;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class AddTransactionActivity extends ProtectedActivity {

  private com.fincket.app.util.CurrencyInput currencyInput;
  private EditText etAmount;
  private EditText etDate;
  private EditText etDescription;

  private RadioButton radioExpense;
  private RadioButton radioIncome;

  private Spinner spinnerCategory;

  private Button btnSaveTransaction;

  private TextView tvPageTitle;

  private TransactionViewModel transactionViewModel;
  private CategoryViewModel categoryViewModel;

  private boolean restoredForm;
  private int restoredCategory = -1;

  @Override
  protected void onSaveInstanceState(Bundle state) {
    if (contentReady && currencyInput != null) {
      currencyInput.saveState(state);
      int i = spinnerCategory.getSelectedItemPosition();
      if (i >= 0 && i < categoryList.size())
        state.putInt("form.category", categoryList.get(i).getId());
      state.putBoolean("form.ready", editingTransaction != null);
    }
    super.onSaveInstanceState(state);
  }

  private int transactionId = -1;

  private Transaction editingTransaction;

  private final List<Category> categoryList = new ArrayList<>();

  private ArrayAdapter<String> categoryAdapter;

  @Override
  protected void onCreate(Bundle savedInstanceState) {

    super.onCreate(savedInstanceState);
    if (!contentReady) return;

    setContentView(R.layout.activity_add_transaction);

    initializeViews();

    currencyInput.restoreState(savedInstanceState);
    if (savedInstanceState != null) {
      restoredForm = savedInstanceState.getBoolean("form.ready");
      restoredCategory = savedInstanceState.getInt("form.category", -1);
    }
    setupViewModels();

    setupCategories();

    setupDatePicker();

    checkEditMode();

    setupSaveButton();
    transactionViewModel
        .writeState()
        .observe(
            this,
            state -> {
              btnSaveTransaction.setEnabled(
                  !transactionViewModel.busy()
                      && (transactionId == -1 || editingTransaction != null));
              if (state == TransactionViewModel.Write.FAILED) {
                transactionViewModel.consumed();
                Toast.makeText(this, R.string.write_failed, Toast.LENGTH_LONG).show();
              } else if (state == TransactionViewModel.Write.CREATED
                  || state == TransactionViewModel.Write.UPDATED) {
                Toast.makeText(
                        this,
                        state == TransactionViewModel.Write.CREATED
                            ? R.string.phase3_52
                            : R.string.phase3_53,
                        Toast.LENGTH_SHORT)
                    .show();
                finish();
              }
            });
    if (savedInstanceState == null
        && transactionId == -1
        && getIntent().hasExtra("receipt_amount")) {
      try {
        currencyInput.setBase(
            new java.math.BigDecimal(getIntent().getStringExtra("receipt_amount")));
      } catch (Exception ignored) {
        etAmount.setText("");
      }
      if ("rial".equals(getIntent().getStringExtra("receipt_currency"))) {
        SmartUi.dialog(this)
            .setMessage(R.string.receipt_convert_question)
            .setPositiveButton(
                R.string.receipt_convert,
                (d, w) -> {
                  try {
                    currencyInput.setBase(
                        new java.math.BigDecimal(getIntent().getStringExtra("receipt_amount"))
                            .movePointLeft(1));
                  } catch (NumberFormatException ignored) {
                  }
                })
            .setNegativeButton(android.R.string.cancel, null)
            .show();
      }
      etDescription.setText(getIntent().getStringExtra("receipt_shop"));
      radioExpense.setChecked(true);
      String date = getIntent().getStringExtra("receipt_date");
      try {
        if (date != null && date.matches("1[34][0-9]{2}-[0-9]{2}-[0-9]{2}")) {
          String[] parts = date.split("-");
          android.icu.util.Calendar c =
              android.icu.util.Calendar.getInstance(
                  new android.icu.util.ULocale("fa_IR@calendar=persian"));
          c.clear();
          c.setLenient(false);
          c.set(
              Integer.parseInt(parts[0]),
              Integer.parseInt(parts[1]) - 1,
              Integer.parseInt(parts[2]));
          date = new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
        }
        etDate.setText(com.fincket.app.util.DateKey.normalize(date));
      } catch (Exception ignored) {
        etDate.setText("");
      }
      if (!"rial".equals(getIntent().getStringExtra("receipt_currency")))
        SmartUi.dialog(this)
            .setMessage(
                getString(R.string.receipt_verify)
                    + " "
                    + getIntent().getStringExtra("receipt_currency"))
            .setPositiveButton(android.R.string.ok, null)
            .show();
    }
  }

  private void initializeViews() {

    tvPageTitle = findViewById(R.id.tvPageTitle);

    etAmount = findViewById(R.id.etAmount);
    currencyInput = new com.fincket.app.util.CurrencyInput(etAmount);

    etDate = findViewById(R.id.etDate);

    etDescription = findViewById(R.id.etDescription);

    radioExpense = findViewById(R.id.radioExpense);

    radioIncome = findViewById(R.id.radioIncome);

    spinnerCategory = findViewById(R.id.spinnerCategory);

    btnSaveTransaction = findViewById(R.id.btnSaveTransaction);
  }

  private void setupViewModels() {

    transactionViewModel = new ViewModelProvider(this).get(TransactionViewModel.class);

    categoryViewModel = new ViewModelProvider(this).get(CategoryViewModel.class);
  }

  private void setupCategories() {

    categoryAdapter =
        new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, new ArrayList<>());

    categoryAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

    spinnerCategory.setAdapter(categoryAdapter);

    categoryViewModel
        .getAllCategories()
        .observe(
            this,
            categories -> {
              categoryList.clear();

              categoryAdapter.clear();

              if (categories != null) {

                categoryList.addAll(categories);

                for (Category category : categories) {

                  categoryAdapter.add(category.getName());
                }
              }

              categoryAdapter.notifyDataSetChanged();

              if (restoredCategory != -1) selectCategory(restoredCategory);
              else if (editingTransaction != null) {

                selectCategory(editingTransaction.getCategoryId());
              }
            });
  }

  private void selectCategory(int categoryId) {

    for (int i = 0; i < categoryList.size(); i++) {

      if (categoryList.get(i).getId() == categoryId) {

        spinnerCategory.setSelection(i);

        return;
      }
    }
  }

  private void setupDatePicker() {

    Calendar calendar = Calendar.getInstance(java.util.Locale.US);

    if (etDate.getText().toString().isEmpty()) {

      String today =
          String.format(
              Locale.US,
              "%04d-%02d-%02d",
              calendar.get(Calendar.YEAR),
              calendar.get(Calendar.MONTH) + 1,
              calendar.get(Calendar.DAY_OF_MONTH));

      etDate.setText(today);
    }

    etDate.setOnClickListener(
        view -> {
          if ("fa".equals(getResources().getConfiguration().getLocales().get(0).getLanguage())) {
            com.fincket.app.util.PersianDatePicker.show(
                this, etDate.getText().toString(), etDate::setText);
            return;
          }
          try {
            calendar.setTime(
                new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    .parse(etDate.getText().toString()));
          } catch (Exception ignored) {
          }

          int year = calendar.get(Calendar.YEAR);

          int month = calendar.get(Calendar.MONTH);

          int day = calendar.get(Calendar.DAY_OF_MONTH);

          DatePickerDialog dialog =
              new DatePickerDialog(
                  this,
                  (datePicker, selectedYear, selectedMonth, selectedDay) -> {
                    String selectedDate =
                        String.format(
                            Locale.US,
                            "%04d-%02d-%02d",
                            selectedYear,
                            selectedMonth + 1,
                            selectedDay);

                    etDate.setText(selectedDate);
                  },
                  year,
                  month,
                  day);

          dialog.show();
        });
  }

  private void checkEditMode() {

    transactionId = getIntent().getIntExtra("transaction_id", -1);

    if (transactionId != -1) {

      tvPageTitle.setText(getString(R.string.phase3_44));

      btnSaveTransaction.setText(getString(R.string.phase3_54));

      loadTransaction(transactionId);

    } else {

      tvPageTitle.setText(getString(R.string.add_transaction_title));

      btnSaveTransaction.setText(getString(R.string.save_transaction));
    }
  }

  private void loadTransaction(int id) {

    transactionViewModel.getTransactionById(
        id,
        transaction -> {
          runOnUiThread(
              () -> {
                if (isFinishing() || isDestroyed()) return;
                btnSaveTransaction.setEnabled(!transactionViewModel.busy());

                if (transaction == null) {

                  Toast.makeText(this, getString(R.string.phase3_51), Toast.LENGTH_SHORT).show();

                  finish();

                  return;
                }

                editingTransaction = transaction;

                if (!restoredForm) fillTransactionData(transaction);
              });
        });
  }

  private void fillTransactionData(Transaction transaction) {

    currencyInput.setBase(java.math.BigDecimal.valueOf(transaction.getAmount()));

    etDate.setText(transaction.getDate());

    etDescription.setText(transaction.getDescription());

    if ("Income".equals(transaction.getType())) {

      radioIncome.setChecked(true);

    } else {

      radioExpense.setChecked(true);
    }

    selectCategory(transaction.getCategoryId());
  }

  private void setupSaveButton() {

    btnSaveTransaction.setOnClickListener(view -> saveTransaction());
  }

  private void saveTransaction() {

    String amountText = etAmount.getText().toString().trim();

    String date = etDate.getText().toString().trim();

    String description = etDescription.getText().toString().trim();

    if (amountText.isEmpty()) {

      etAmount.setError(getString(R.string.phase3_48));

      return;
    }

    if (date.isEmpty()) {

      etDate.setError(getString(R.string.phase3_50));

      return;
    }

    if (categoryList.isEmpty()) {

      Toast.makeText(this, getString(R.string.phase3_47), Toast.LENGTH_SHORT).show();

      return;
    }

    try {
      date = com.fincket.app.util.DateKey.normalize(date);
    } catch (IllegalArgumentException e) {
      etDate.setError(getString(R.string.phase3_46));
      return;
    }

    double amount;

    try {

      amount = currencyInput.amount();

    } catch (NumberFormatException e) {

      etAmount.setError(getString(R.string.phase3_45));

      return;
    }

    if (amount <= 0) {

      etAmount.setError(getString(R.string.phase3_43));

      return;
    }

    String type;

    if (radioIncome.isChecked()) {

      type = "Income";

    } else {

      type = "Expense";
    }

    int selectedPosition = spinnerCategory.getSelectedItemPosition();

    if (selectedPosition < 0 || selectedPosition >= categoryList.size()) {

      Toast.makeText(this, getString(R.string.phase3_49), Toast.LENGTH_SHORT).show();

      return;
    }

    int categoryId = categoryList.get(selectedPosition).getId();

    if (transactionId != -1 && editingTransaction == null) return;
    Transaction row = new Transaction(amount, type, date, categoryId, description);
    if (transactionId != -1) row.setId(transactionId);
    transactionViewModel.save(row);
  }
}
